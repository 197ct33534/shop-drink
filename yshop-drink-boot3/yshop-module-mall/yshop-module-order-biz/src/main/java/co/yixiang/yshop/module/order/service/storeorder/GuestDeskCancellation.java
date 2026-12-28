package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import co.yixiang.yshop.module.product.enums.product.DefaultOption;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.paymentStatus;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.preparationStatus;
import static co.yixiang.yshop.module.order.service.storeorder.GuestOrderWriter.hasDefaultSku;

@Service
@RequiredArgsConstructor
public class GuestDeskCancellation {
    /** Trả mỗi người theo đúng cách người đó đã trả, dùng cho đơn thu nhiều lần. */
    public static final String AS_PAID = "as_paid";
    private static final int CANCELED = -2;
    private static final String VIETQR = PayTypeEnum.VIETQR_SIMULATED.getValue();
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn.");
    private static final ErrorCode CANCEL_UNAVAILABLE = new ErrorCode(409, "Không thể hủy đơn này.");
    private static final ErrorCode STALE_ORDER = new ErrorCode(409, "Trạng thái đơn đã thay đổi. Vui lòng tải lại đơn trước khi hủy.");

    private static final ErrorCode NOTHING_TO_REFUND = new ErrorCode(400, "Đơn này không có khoản hoàn tại quầy.");
    private static final ErrorCode REFUND_UNAVAILABLE = new ErrorCode(409, "Đơn này không có khoản đang chờ hoàn tại quầy.");
    private static final ErrorCode REFUND_AMOUNT = new ErrorCode(409, "Số tiền hoàn phải khớp số tiền đã thu.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final OpenShift openShift;

    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót khoản người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result cancel(Long orderId, Long requestedShop, String reason, String expectedPaymentStatus,
                         String expectedCollected, String expectedPreparationStatus, String refundMethod) {
        return cancel(orderId, requestedShop, reason, expectedPaymentStatus, expectedCollected, expectedPreparationStatus,
                refundMethod, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result cancelDelivery(Long orderId, Long requestedShop, String reason, String expectedPaymentStatus,
                                 String expectedPreparationStatus, String refundMethod) {
        return cancel(orderId, requestedShop, reason, expectedPaymentStatus, null, expectedPreparationStatus, refundMethod, true);
    }

    /**
     * {@code refundMethod} là lời xác nhận của nhân viên: đã trả tiền cho khách bằng cách đó.
     * Để trống khi chưa trả. Đơn đã thu khi đó chờ {@link #refund}, sổ quầy chưa ghi khoản hoàn.
     * {@code expectedCollected} là số đã thu nhân viên đang thấy ở đơn thu dở. Người khác vừa thu thêm thì từ chối,
     * nếu không sổ sẽ ghi hoàn nhiều hơn số tiền đã đưa cho khách.
     */
    private Result cancel(Long orderId, Long requestedShop, String reason, String expectedPaymentStatus,
                          String expectedCollected, String expectedPreparationStatus, String refundMethod, boolean delivery) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        String normalizedReason = reason.strip();
        if (normalizedReason.isEmpty() || normalizedReason.codePoints().anyMatch(Character::isISOControl)) {
            throw exception(new ErrorCode(400, "Vui lòng nhập lý do hủy hợp lệ."));
        }

        // Share the order row lock with preparation and payment capture.
        String scope = (delivery ? GuestOrderScope.DELIVERY : GuestOrderScope.DESK)
                + " AND pay_type IN ('cash', 'bank_transfer', 'mixed', 'vietqr_simulated')";
        var orders = jdbc.query("""
                SELECT status, paid, refund_status, pay_type, collected_price
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0
                  AND %s
                  AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(scope), (rs, row) -> new Order(rs.getInt("status"), rs.getBoolean("paid"),
                rs.getInt("refund_status"), rs.getString("pay_type"), rs.getBigDecimal("collected_price")), orderId, shopId);
        if (orders.isEmpty()) {
            throw exception(delivery ? new ErrorCode(404, "Không tìm thấy đơn giao hàng.") : ORDER_UNAVAILABLE);
        }
        var order = orders.get(0);
        if (order.status() == CANCELED) {
            var saved = result(orderId);
            if (!normalizedReason.equals(saved.reason())) {
                throw exception(CANCEL_UNAVAILABLE);
            }
            return saved;
        }
        if (order.status() < 0 || order.status() > 3 || order.refundStatus() != 0) {
            throw exception(CANCEL_UNAVAILABLE);
        }
        boolean partial = !order.paid() && order.collected() != null;
        if (!expectedPaymentStatus.equals(paymentStatus(order.paid(), 0, partial))
                || partial && (expectedCollected == null || order.collected().compareTo(new BigDecimal(expectedCollected)) != 0)
                || !expectedPreparationStatus.equals(preparationStatus(order.status()))) {
            throw exception(STALE_ORDER);
        }

        var now = LocalDateTime.now().withNano(0);
        // Đơn thu dở cũng có tiền phải trả lại khách.
        boolean received = order.paid() || partial;
        boolean paidAtDesk = received && !VIETQR.equals(order.payType());
        if (refundMethod != null && !paidAtDesk) {
            throw exception(NOTHING_TO_REFUND);
        }
        var captures = paidAtDesk ? captures(orderId, shopId, order.collected()) : List.<Entry>of();
        int refundStatus = !received ? 0 : refundMethod == null ? 1 : 2;
        BigDecimal returned = refundStatus == 2 ? total(captures) : BigDecimal.ZERO;
        if (refundStatus == 2) {
            recordRefund(orderId, shopId, actorId, refunds(captures, refundMethod), now);
        }
        // Chưa pha thì món chưa dùng tới nguyên liệu, trả lại tồn dù đơn đã thu tiền hay chưa.
        boolean restocked = order.status() == 0 && restoreStock(orderId, shopId);
        if (jdbc.update("""
                UPDATE yshop_store_order
                SET status=?, refund_status=?, refund_price=?, update_time=?
                WHERE id=? AND shop_id=? AND status=?
                """, CANCELED, refundStatus, returned, now, orderId, shopId, order.status()) != 1) {
            throw exception(CANCEL_UNAVAILABLE);
        }
        jdbc.update("""
                INSERT INTO yshop_store_guest_cancel_log
                    (order_id, actor_id, previous_status, reason, restocked, refunded_amount, canceled_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, orderId, actorId, order.status(), normalizedReason, restocked, returned, now);
        if (delivery) {
            jdbc.update("""
                    INSERT INTO yshop_store_order_status (oid, change_type, change_message, change_time)
                    VALUES (?, ?, ?, ?)
                    """, orderId, "cancel_delivery", "Đã hủy đơn giao hàng mô phỏng", now);
        }
        return result(orderId);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result refund(Long orderId, Long requestedShop, String amount, String refundMethod) {
        return refund(orderId, requestedShop, amount, refundMethod, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result refundDelivery(Long orderId, Long requestedShop, String amount, String refundMethod) {
        return refund(orderId, requestedShop, amount, refundMethod, true);
    }

    /**
     * Ghi nhận đã trả tiền cho khách của một đơn đã hủy trước đó. Khoản hoàn tính vào ca và ngày trả tiền.
     * Luôn hoàn hết số đã thu trong một lần, nên tổng hoàn không vượt tổng thu.
     */
    private Result refund(Long orderId, Long requestedShop, String amount, String refundMethod, boolean delivery) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        var orders = jdbc.query("""
                SELECT status, paid, refund_status, pay_type, collected_price
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0 AND %s AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(delivery ? GuestOrderScope.DELIVERY : GuestOrderScope.DESK), (rs, row) -> new Order(
                rs.getInt("status"), rs.getBoolean("paid"), rs.getInt("refund_status"), rs.getString("pay_type"),
                rs.getBigDecimal("collected_price")), orderId, shopId);
        if (orders.isEmpty()) {
            throw exception(ORDER_UNAVAILABLE);
        }
        var order = orders.get(0);
        if (order.status() != CANCELED || order.refundStatus() == 0 || VIETQR.equals(order.payType())) {
            throw exception(REFUND_UNAVAILABLE);
        }
        var captures = captures(orderId, shopId, order.collected());
        var captured = total(captures);
        if (captured.compareTo(new BigDecimal(amount)) != 0) {
            throw exception(REFUND_AMOUNT);
        }
        if (order.refundStatus() == 2) {
            var saved = result(orderId);
            if (!byMethod(refunds(captures, refundMethod)).equals(byMethod(entries(orderId, shopId, "REFUND")))) {
                throw exception(new ErrorCode(409, "Đơn này đã được hoàn bằng "
                        + PayTypeEnum.describe(saved.refundMethod()).toLowerCase() + "."));
            }
            return saved;
        }
        var now = LocalDateTime.now().withNano(0);
        recordRefund(orderId, shopId, actorId, refunds(captures, refundMethod), now);
        if (jdbc.update("""
                UPDATE yshop_store_order SET refund_status=2, refund_price=?, update_time=?
                WHERE id=? AND shop_id=? AND refund_status=1
                """, captured, now, orderId, shopId) != 1) {
            throw exception(REFUND_UNAVAILABLE);
        }
        return result(orderId);
    }

    /** Các khoản đã thu trong sổ. Đơn thu một lần có đúng một khoản, đơn tách tiền phải khớp tổng đã thu lưu ở đơn. */
    private List<Entry> captures(Long orderId, Long shopId, BigDecimal collected) {
        var captures = entries(orderId, shopId, "CAPTURE");
        if (collected == null ? captures.size() != 1 : total(captures).compareTo(collected) != 0) {
            throw exception(CANCEL_UNAVAILABLE);
        }
        return captures;
    }

    private List<Entry> entries(Long orderId, Long shopId, String type) {
        return jdbc.query("""
                SELECT event_key, method, amount FROM yshop_store_guest_cash_ledger
                WHERE order_id=? AND shop_id=? AND event_type=? AND currency='VND' ORDER BY id
                """, (rs, row) -> new Entry(rs.getString("event_key"), rs.getString("method"), rs.getBigDecimal("amount")),
                orderId, shopId, type);
    }

    /** Một khoản cho cả đơn, hoặc với {@link #AS_PAID} mỗi lần thu một khoản cùng phương thức: 'capture:2' thành 'refund:2'. */
    private static List<Entry> refunds(List<Entry> captures, String method) {
        return AS_PAID.equals(method) ? captures.stream()
                .map(entry -> new Entry(entry.key().replace("capture", "refund"), entry.method(), entry.amount())).toList()
                : List.of(new Entry("refund", method, total(captures)));
    }

    private static BigDecimal total(List<Entry> entries) {
        return entries.stream().map(Entry::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Map<String, BigInteger> byMethod(List<Entry> entries) {
        return entries.stream().collect(Collectors.toMap(Entry::method, entry -> entry.amount().toBigIntegerExact(), BigInteger::add));
    }

    // Ghi theo cách quán thật sự trả tiền, có thể khác lúc thu, để tiền mặt trong ca khớp két.
    private void recordRefund(Long orderId, Long shopId, Long actorId, List<Entry> refunds, LocalDateTime now) {
        Long shiftId = openShift.lock(shopId);
        refunds.forEach(refund -> jdbc.update("""
                INSERT INTO yshop_store_guest_cash_ledger
                    (order_id, shop_id, actor_id, event_type, method, event_key, currency, amount, occurred_at, shift_id)
                VALUES (?, ?, ?, 'REFUND', ?, ?, 'VND', ?, ?, ?)
                """, orderId, shopId, actorId, refund.method(), refund.key(), refund.amount(), now, shiftId));
    }

    /** Trả tồn cho cả đơn. Món đã bị xóa hoặc đổi tùy chọn thì không trả dòng nào, để đơn vẫn hủy và hoàn tiền được. */
    private boolean restoreStock(Long orderId, Long shopId) {
        var transaction = TransactionAspectSupport.currentTransactionStatus();
        Object beforeRestock = transaction.createSavepoint();
        boolean restored = restoreLines(orderId, shopId);
        if (!restored) {
            transaction.rollbackToSavepoint(beforeRestock);
        }
        transaction.releaseSavepoint(beforeRestock);
        return restored;
    }

    private boolean restoreLines(Long orderId, Long shopId) {
        var lines = jdbc.query("""
                SELECT product_id, number, cart_info FROM yshop_store_order_cart_info WHERE oid=?
                """, (rs, row) -> {
            var snapshot = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
            return new ReservedLine(rs.getLong("product_id"), rs.getInt("number"),
                    snapshot == null ? null : snapshot.sku());
        }, orderId);
        if (lines.isEmpty() || lines.stream().anyMatch(line -> line.sku() == null)) {
            return false;
        }
        lines = lines.stream().sorted(Comparator.comparing(ReservedLine::productId)
                .thenComparing(ReservedLine::sku)).toList();
        for (var line : lines) {
            if (line.quantity() <= 0 || jdbc.update("""
                    UPDATE yshop_store_product SET stock=stock+?, sales=sales-?
                    WHERE id=? AND shop_id=? AND sales>=?
                    """, line.quantity(), line.quantity(), line.productId(), shopId, line.quantity()) != 1) {
                return false;
            }
            // Món không có tùy chọn, kể cả đơn cũ còn lưu giá trị giữ chỗ: trả kho về dòng SKU giữ chỗ nếu món có dòng đó.
            boolean plain = DefaultOption.matches(line.sku());
            if (plain && !hasDefaultSku(jdbc, line.productId())) {
                continue;
            }
            if ((plain ? jdbc.update("""
                    UPDATE yshop_store_product_attr_value SET stock=stock+?, sales=sales-?
                    WHERE product_id=? AND sales>=? AND
                    """ + DefaultOption.SKU_MATCH, line.quantity(), line.quantity(), line.productId(), line.quantity())
                    : jdbc.update("""
                    UPDATE yshop_store_product_attr_value SET stock=stock+?, sales=sales-?
                    WHERE product_id=? AND BINARY sku=BINARY ? AND sales>=?
                    """, line.quantity(), line.quantity(), line.productId(), line.sku(), line.quantity())) != 1) {
                return false;
            }
        }
        return true;
    }

    private Result result(Long orderId) {
        return jdbc.query("""
                SELECT log.reason, log.canceled_at, log.restocked, orders.refund_status, orders.refund_price, %s
                FROM yshop_store_guest_cancel_log log
                JOIN yshop_store_order orders ON orders.id=log.order_id
                WHERE log.order_id=?
                """.formatted(GuestOrderScope.refund("log.order_id")), (rs, row) -> new Result(orderId, "CANCELED", paymentStatus(false, rs.getInt("refund_status")),
                rs.getBigDecimal("refund_price").toBigIntegerExact().toString(), rs.getString("refund_method"),
                rs.getObject("refund_time", LocalDateTime.class), rs.getObject("canceled_at", LocalDateTime.class),
                rs.getString("reason"), rs.getBoolean("restocked")), orderId)
                .stream().findFirst().orElseThrow(() -> exception(CANCEL_UNAVAILABLE));
    }

    private record Order(int status, boolean paid, int refundStatus, String payType, BigDecimal collected) {}
    private record Entry(String key, String method, BigDecimal amount) {}
    private record ReservedLine(Long productId, int quantity, String sku) {}

    /**
     * {@code refundMethod} và {@code refundedAt} để trống tới khi quầy ghi nhận đã trả tiền cho khách.
     * {@code refundMethod} là mixed khi đã trả bằng nhiều cách.
     */
    public record Result(Long id, String preparationStatus, String paymentStatus, String refundedAmount,
                         String refundMethod, LocalDateTime refundedAt,
                         LocalDateTime canceledAt, String reason, boolean restocked) {}
}
