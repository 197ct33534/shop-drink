package co.yixiang.yshop.module.order.controller.app.tableorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.module.order.service.storeorder.GuestOrderScope;
import co.yixiang.yshop.module.order.service.storeorder.GuestOrderWriter;
import co.yixiang.yshop.module.order.service.storeorder.PayosChannels;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService;
import co.yixiang.yshop.module.store.service.delivery.DeliveryQuoteService;
import co.yixiang.yshop.module.store.service.hours.ShopHours;
import co.yixiang.yshop.module.store.service.hours.ShopHoursService;
import co.yixiang.yshop.module.store.service.policy.ShopPolicyService;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class GuestTableOrderService {
    private static final ErrorCode TABLE_UNAVAILABLE = new ErrorCode(404, "Mã QR bàn không còn sử dụng được");
    private static final ErrorCode STALE_PRICE = new ErrorCode(1009000101, "Giá đã thay đổi. Vui lòng xem lại báo giá.");
    private static final ErrorCode REQUEST_CHANGED = new ErrorCode(409, "Mã yêu cầu đã được dùng cho một danh sách món khác.");
    private static final ErrorCode ORDERING_DISABLED = new ErrorCode(403, "Chi nhánh chưa nhận đơn qua mã QR.");
    private static final ErrorCode RECEIPT_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn hàng.");
    private static final ErrorCode DELIVERY_UNAVAILABLE = new ErrorCode(404, "Chi nhánh chưa nhận giao hàng.");
    private static final ErrorCode MINIMUM_ORDER = new ErrorCode(400, "Giá trị món chưa đạt mức tối thiểu để giao hàng.");
    private static final ErrorCode ORDER_LIMIT = new ErrorCode(400, "Tổng đơn vượt hạn mức.");
    private static final BigDecimal MAX_TOTAL = BigDecimal.valueOf(999_999_999);
    private static final Pattern ORDER_ID_FORMAT = Pattern.compile("[a-f0-9]{32}");
    private static final Pattern REQUEST_ID_FORMAT = Pattern.compile("[A-Za-z0-9_-]{22,64}");

    @Value("${YSHOP_GUEST_TABLE_ORDERS_ENABLED:false}")
    private boolean orderingEnabled;

    private final JdbcTemplate jdbc;
    private final StoreTableQuoteService quotes;
    private final GuestOrderWriter writer;
    private final DeliveryQuoteService deliveryQuotes;
    private final ShopHoursService hours;
    private final ShopPolicyService policies;
    private final PayosChannels transferQr;

    @Transactional
    public CreatedTableOrder create(AppGuestTableOrderController.CreateRequest request) {
        if (!orderingEnabled) {
            throw exception(ORDERING_DISABLED);
        }
        // Shares the table row lock with QR disable and rotation. It also serializes retries per table.
        var tables = jdbc.query("SELECT id, shop_id, label FROM yshop_store_table WHERE token=? AND enabled=b'1' FOR UPDATE",
                (rs, row) -> new Table(rs.getLong("id"), rs.getLong("shop_id"), rs.getString("label")), request.token());
        if (tables.isEmpty()) {
            throw exception(TABLE_UNAVAILABLE);
        }
        var table = tables.get(0);
        Long tableId = table.id();
        String key = DigestUtil.sha256Hex(request.requestId());
        var digestFields = request.voucherCode() == null
                ? List.of(request.expectedTotal(), request.items())
                : List.of(request.expectedTotal(), request.items(), request.voucherCode());
        String digest = DigestUtil.sha256Hex(JsonUtils.toJsonString(digestFields));
        var existing = jdbc.query("""
                SELECT order_id, number_id, total_price, coupon_price, pay_price, guest_request_hash
                FROM yshop_store_order WHERE guest_table_id=? AND guest_request_key=?
                """, (rs, row) -> {
            if (!digest.equals(rs.getString("guest_request_hash"))) {
                throw exception(REQUEST_CHANGED);
            }
            return new CreatedTableOrder(rs.getString("order_id"), rs.getLong("number_id"), "VND",
                    rs.getBigDecimal("total_price").toBigIntegerExact().toString(),
                    rs.getBigDecimal("coupon_price").toBigIntegerExact().toString(),
                    rs.getBigDecimal("pay_price").toBigIntegerExact().toString());
        }, tableId, key);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        hours.requireAccepting(table.shopId());
        Long policyId = policies.requireAgreed(table.shopId(), request.policyId());

        var quote = quotes.quote(request.token(), request.items(), request.voucherCode());
        if (!quote.total().equals(request.expectedTotal())) {
            throw exception(STALE_PRICE);
        }
        // Đọc chi nhánh trước khi khóa món. Đơn giao hàng khóa chi nhánh rồi mới khóa món, nên INSERT ... SELECT từ bảng
        // chi nhánh sau khi đã giữ món sẽ khóa chéo với nó.
        var shopNames = jdbc.queryForList("SELECT name FROM yshop_store_shop WHERE id=? AND status=1", String.class,
                table.shopId());
        if (shopNames.isEmpty()) {
            throw exception(TABLE_UNAVAILABLE);
        }
        writer.reserve(quote);

        var order = writer.nextOrder();
        String orderId = order.orderId();
        var now = LocalDateTime.now();
        jdbc.update("""
                INSERT INTO yshop_store_order
                    (order_id, shop_id, shop_name, uid, total_num, total_price, coupon_price, pay_price,
                     pay_type, order_type, mark, cost, number_id, create_time, update_time,
                     guest_table_id, guest_table_label, currency, guest_request_key, guest_request_hash,
                     order_source, service_mode, guest_policy_id)
                VALUES (?, ?, ?, 0, ?, ?, ?, ?, 'cash', 'desk', '', 0, ?, ?, ?,
                        ?, ?, 'VND', ?, ?, 'QR', 'DINE_IN', ?)
                """, orderId, table.shopId(), shopNames.get(0),
                quote.items().stream().mapToInt(StoreTableQuoteService.QuoteLine::quantity).sum(),
                new BigDecimal(quote.subtotal()), new BigDecimal(quote.discount()), new BigDecimal(quote.total()),
                order.numberId(), now, now, tableId, table.label(), key, digest,
                policyId);
        writer.saveSnapshots(orderId, quote, "Đã nhận đơn tại bàn", now);
        return new CreatedTableOrder(orderId, order.numberId(), "VND", quote.subtotal(), quote.discount(), quote.total());
    }

    /** Prices a delivery cart from the live catalog, with the same rules as {@link #createDelivery}. */
    @Transactional(readOnly = true)
    public DeliveryCart quoteDelivery(AppGuestDeliveryOrderController.QuoteRequest request) {
        var delivery = deliveryQuotes.quote(request.shopId(), request.destinationId());
        var quote = quotes.quoteShop(request.shopId(), request.items());
        var total = new BigDecimal(quote.total()).add(new BigDecimal(delivery.deliveryFee()));
        if (total.compareTo(MAX_TOTAL) > 0) {
            throw exception(ORDER_LIMIT);
        }
        return new DeliveryCart(request.shopId(), delivery.destinationId(), delivery.distanceMeters(), "VND",
                quote.items(), quote.subtotal(), delivery.deliveryFee(), delivery.minimumOrderAmount(),
                total.toPlainString(), delivery.simulated(), hours.status(request.shopId(), Instant.now()));
    }

    @Transactional
    public CreatedOrder createDelivery(AppGuestDeliveryOrderController.CreateRequest request) {
        deliveryQuotes.requireSimulated();
        // Serialize delivery retries and prevent changes to the branch fee/range during order creation.
        var branches = jdbc.queryForList("SELECT id FROM yshop_store_shop WHERE id=? FOR UPDATE",
                Long.class, request.shopId());
        if (branches.isEmpty()) {
            throw exception(DELIVERY_UNAVAILABLE);
        }
        String key = DigestUtil.sha256Hex(request.requestId());
        String digest = DigestUtil.sha256Hex(JsonUtils.toJsonString(
                List.of(request.destinationId(), request.expectedTotal(), request.items())));
        var existing = jdbc.query("""
                SELECT order_id, number_id, pay_price, guest_request_hash
                FROM yshop_store_order WHERE shop_id=? AND guest_delivery_request_key=?
                """, (rs, row) -> {
            if (!digest.equals(rs.getString("guest_request_hash"))) {
                throw exception(REQUEST_CHANGED);
            }
            return new CreatedOrder(rs.getString("order_id"), rs.getLong("number_id"), "VND",
                    rs.getBigDecimal("pay_price").toBigIntegerExact().toString());
        }, request.shopId(), key);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        hours.requireAccepting(request.shopId());
        Long policyId = policies.requireAgreed(request.shopId(), request.policyId());

        var delivery = deliveryQuotes.quote(request.shopId(), request.destinationId());
        var quote = quotes.quoteShop(request.shopId(), request.items());
        var subtotal = new BigDecimal(quote.total());
        if (subtotal.compareTo(new BigDecimal(delivery.minimumOrderAmount())) < 0) {
            throw exception(MINIMUM_ORDER);
        }
        var fee = new BigDecimal(delivery.deliveryFee());
        var total = subtotal.add(fee);
        if (total.compareTo(MAX_TOTAL) > 0 || !total.toPlainString().equals(request.expectedTotal())) {
            throw exception(STALE_PRICE);
        }
        writer.reserve(quote);

        var order = writer.nextOrder();
        String orderId = order.orderId();
        var now = LocalDateTime.now();
        if (jdbc.update("""
                INSERT INTO yshop_store_order
                    (order_id, shop_id, shop_name, uid, total_num, total_price, pay_price,
                     total_postage, pay_postage, user_address, pay_type, order_type, mark, cost,
                     number_id, create_time, update_time, currency, guest_request_key, guest_request_hash,
                     guest_delivery_request_key, guest_delivery_destination_id, guest_delivery_distance_meters,
                     order_source, service_mode, guest_policy_id)
                SELECT ?, s.id, s.name, 0, ?, ?, ?, ?, ?, ?, 'cash', 'takeout', '', 0,
                       ?, ?, ?, 'VND', ?, ?, ?, ?, ?, 'WEB', 'DELIVERY', ?
                FROM yshop_store_shop s WHERE s.id=? AND s.status=1
                """, orderId, quote.items().stream().mapToInt(StoreTableQuoteService.QuoteLine::quantity).sum(),
                subtotal, total, fee, fee, delivery.address(), order.numberId(), now, now, key, digest, key,
                delivery.destinationId(), delivery.distanceMeters(), policyId, request.shopId()) != 1) {
            throw exception(DELIVERY_UNAVAILABLE);
        }
        writer.saveSnapshots(orderId, quote, "Đã nhận đơn giao hàng mô phỏng", now);
        return new CreatedOrder(orderId, order.numberId(), "VND", total.toPlainString());
    }

    public OrderReceipt getReceipt(AppGuestTableOrderController.ReceiptRequest request) {
        String key = receiptKey(request);
        return jdbc.query("""
                SELECT id, shop_id, order_id, number_id, guest_table_label, currency, total_price, coupon_price, pay_price,
                       collected_price, refund_price, status, paid, refund_status, guest_policy_id
                FROM yshop_store_order
                WHERE order_id=? AND uid=0 AND %s AND guest_request_key=?
                  AND COALESCE(is_system_del, 0)=0
                """.formatted(GuestOrderScope.QR), (rs, row) -> {
            var collected = rs.getBigDecimal("collected_price");
            String payment = paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status"), collected != null);
            return new OrderReceipt(rs.getString("order_id"), rs.getLong("number_id"),
                rs.getString("guest_table_label"), rs.getString("currency"),
                rs.getBigDecimal("total_price").toBigIntegerExact().toString(),
                rs.getBigDecimal("coupon_price").toBigIntegerExact().toString(),
                rs.getBigDecimal("pay_price").toBigIntegerExact().toString(),
                preparationStatus(rs.getInt("status")),
                payment, snapshots(rs.getLong("id")), !"PARTIALLY_PAID".equals(payment) ? null
                        : rs.getBigDecimal("pay_price").subtract(collected).toBigIntegerExact().toString(),
                rs.getBigDecimal("refund_price").signum() == 0 ? null
                        : rs.getBigDecimal("refund_price").toBigIntegerExact().toString(),
                rs.getObject("guest_policy_id", Long.class), transferQr.mode(rs.getLong("shop_id")));
        }, request.orderId(), key)
                .stream().findFirst().orElseThrow(() -> exception(RECEIPT_UNAVAILABLE));
    }

    public DeliveryReceipt getDeliveryReceipt(AppGuestTableOrderController.ReceiptRequest request) {
        String key = receiptKey(request);
        return jdbc.query("""
                SELECT id, order_id, number_id, currency, total_price, pay_price, pay_postage, pay_type,
                       user_address, guest_delivery_destination_id, guest_delivery_distance_meters,
                       status, paid, refund_status, guest_policy_id
                FROM yshop_store_order
                WHERE order_id=? AND uid=0 AND order_type='takeout'
                  AND guest_delivery_request_key=? AND COALESCE(is_system_del, 0)=0
                """, (rs, row) -> new DeliveryReceipt(rs.getString("order_id"), rs.getLong("number_id"),
                rs.getString("currency"), rs.getBigDecimal("total_price").toBigIntegerExact().toString(),
                rs.getBigDecimal("pay_price").toBigIntegerExact().toString(),
                rs.getBigDecimal("pay_postage").toBigIntegerExact().toString(), rs.getString("user_address"),
                rs.getString("guest_delivery_destination_id"), rs.getLong("guest_delivery_distance_meters"),
                preparationStatus(rs.getInt("status")),
                paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status")),
                rs.getString("pay_type"), snapshots(rs.getLong("id")), rs.getObject("guest_policy_id", Long.class)), request.orderId(), key)
                .stream().findFirst().orElseThrow(() -> exception(RECEIPT_UNAVAILABLE));
    }

    /** Lines saved with the order, so a receipt keeps its content after the catalog changes. */
    private List<ReceiptLine> snapshots(long orderId) {
        return jdbc.query("""
                SELECT i.title, i.number, i.price, i.cart_info, %s AS returned
                FROM yshop_store_order_cart_info i WHERE i.oid=? ORDER BY i.id
                """.formatted(GuestOrderScope.RETURNED_CUPS), (rs, row) -> {
            var line = JsonUtils.parseObject(rs.getString("cart_info"), StoreTableQuoteService.QuoteLine.class);
            var price = rs.getBigDecimal("price").toBigIntegerExact();
            int quantity = rs.getInt("number");
            var options = line == null ? List.<String>of() : line.optionLabels();
            return new ReceiptLine(rs.getString("title"), quantity, options, line == null ? null : line.note(),
                    price.toString(), price.multiply(BigInteger.valueOf(quantity)).toString(),
                    rs.getInt("returned") == 0 ? null : rs.getInt("returned"));
        }, orderId);
    }

    private static String receiptKey(AppGuestTableOrderController.ReceiptRequest request) {
        if (request.orderId() == null || !ORDER_ID_FORMAT.matcher(request.orderId()).matches()
                || request.requestId() == null || !REQUEST_ID_FORMAT.matcher(request.requestId()).matches()) {
            throw exception(RECEIPT_UNAVAILABLE);
        }
        return DigestUtil.sha256Hex(request.requestId());
    }

    public static String preparationStatus(int status) {
        return switch (status) {
            case 0 -> "PENDING";
            case 1 -> "PREPARING";
            case 2 -> "READY";
            case 3 -> "COMPLETED";
            case -2 -> "CANCELED";
            default -> "UNKNOWN";
        };
    }

    public static String paymentStatus(boolean paid, int refundStatus) {
        return switch (refundStatus) {
            case 2 -> "REFUNDED";
            case 1 -> "REFUND_REVIEW";
            default -> paid ? "PAID" : "UNPAID";
        };
    }

    /** {@code partial} là đã có lần thu tách tiền. Khi thu đủ hoặc đã hủy, trạng thái không khác đơn thu một lần. */
    public static String paymentStatus(boolean paid, int refundStatus, boolean partial) {
        return partial && !paid && refundStatus == 0 ? "PARTIALLY_PAID" : paymentStatus(paid, refundStatus);
    }

    public record CreatedOrder(String orderId, Long numberId, String currency, String total) {}

    public record CreatedTableOrder(String orderId, Long numberId, String currency, String subtotal,
                                    String discount, String total) {}

    /** {@code remaining} chỉ có khi đơn đã thu một phần. {@code refunded} là tổng quán đã trả lại, chỉ có khi đã hoàn. {@code policyId} là bản chính sách khách đã đồng ý.
     * {@code transferQr} là payos hoặc simulated khi khách tự lấy được mã VietQR cho đơn. */
    public record OrderReceipt(String orderId, Long numberId, String tableLabel, String currency, String subtotal,
                               String discount, String total,
                               String preparationStatus, String paymentStatus, List<ReceiptLine> items,
                               @JsonInclude(JsonInclude.Include.NON_NULL) String remaining,
                               @JsonInclude(JsonInclude.Include.NON_NULL) String refunded,
                               @JsonInclude(JsonInclude.Include.NON_NULL) Long policyId,
                               @JsonInclude(JsonInclude.Include.NON_NULL) String transferQr) {}

    public record ReceiptLine(String name, int quantity, List<String> options,
                              @JsonInclude(JsonInclude.Include.NON_NULL) String note,
                              String unitPrice, String lineTotal,
                              @JsonInclude(JsonInclude.Include.NON_NULL) Integer returned) {}

    public record DeliveryCart(Integer shopId, String destinationId, long distanceMeters, String currency,
                               List<StoreTableQuoteService.QuoteLine> items, String subtotal, String deliveryFee,
                               String minimumOrderAmount, String total, boolean simulated,
                               ShopHours.Status ordering) {}

    private record Table(Long id, Long shopId, String label) {}

    public record DeliveryReceipt(String orderId, Long numberId, String currency, String subtotal, String total,
                                  String deliveryFee, String address, String destinationId, long distanceMeters,
                                  String preparationStatus, String paymentStatus, String paymentMethod,
                                  List<ReceiptLine> items,
                                  @JsonInclude(JsonInclude.Include.NON_NULL) Long policyId) {}
}
