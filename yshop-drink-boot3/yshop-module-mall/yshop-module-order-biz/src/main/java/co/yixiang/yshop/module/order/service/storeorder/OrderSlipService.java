package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.paymentStatus;

/**
 * Phiếu tính tiền, lấy từ dữ liệu lưu lúc bán nên đổi giá hay đổi tên món không làm phiếu cũ thay đổi.
 * Chỉ đọc đơn và ghi nhận lượt in. Không đụng tới đơn, sổ thu hay ca. Phiếu này không phải hóa đơn điện tử.
 */
@Service
@RequiredArgsConstructor
public class OrderSlipService {
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final OrderPayments payments;
    private final PartialRefundService partialRefunds;

    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót khoản người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Slip print(Long orderId, Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        // Khóa đơn để hai lần bấm in cùng lúc không cùng ra "bản đầu".
        var kinds = jdbc.query("""
                SELECT status, paid, collected_price FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0 AND %s AND currency='VND' AND COALESCE(is_system_del,0)=0 FOR UPDATE
                """.formatted(GuestOrderScope.DESK), (rs, row) -> rs.getInt("status") < 0 ? Kind.CANCELED
                : rs.getBoolean("paid") ? Kind.PAID
                : rs.getBigDecimal("collected_price") != null ? Kind.PARTIAL : Kind.PROVISIONAL, orderId, shopId);
        if (kinds.isEmpty()) {
            throw exception(ORDER_UNAVAILABLE);
        }
        var kind = kinds.get(0);
        long earlier = jdbc.queryForObject("SELECT COUNT(*) FROM yshop_store_receipt_print WHERE order_id=? AND kind=?",
                Long.class, orderId, kind.name());
        var now = LocalDateTime.now().withNano(0);
        jdbc.update("INSERT INTO yshop_store_receipt_print (order_id, kind, actor_id, printed_at) VALUES (?, ?, ?, ?)",
                orderId, kind.name(), actorId, now);
        var lines = jdbc.query("SELECT title, number, price, cart_info FROM yshop_store_order_cart_info WHERE oid=? ORDER BY id",
                (rs, row) -> {
                    var saved = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
                    var price = rs.getBigDecimal("price");
                    int quantity = rs.getInt("number");
                    return new Line(rs.getString("title"), saved == null ? List.of() : saved.optionLabels(),
                            saved == null ? null : saved.note(), quantity, money(price),
                            money(price.multiply(BigDecimal.valueOf(quantity))));
                }, orderId);
        var parts = payments.list(orderId).stream().map(SplitPaymentService::view).toList();
        var refunds = partialRefunds.views(orderId);
        return jdbc.queryForObject("""
                SELECT o.id, o.order_id, o.number_id, o.shop_name, s.address, s.mobile, %s AS table_label, o.service_mode,
                       o.create_time, o.pay_time, o.total_price, o.coupon_price, o.pay_price, o.collected_price, o.refund_price, o.paid, o.refund_status, o.pay_type,
                       l.tendered, IF(l.actor_id=0, 'payOS tự động', u.nickname) AS nickname
                FROM yshop_store_order o
                LEFT JOIN yshop_store_shop s ON s.id=o.shop_id
                LEFT JOIN yshop_store_guest_cash_ledger l ON l.order_id=o.id AND l.event_key='capture'
                LEFT JOIN system_users u ON u.id=l.actor_id
                WHERE o.id=?
                """.formatted(GuestOrderScope.SERVING_LABEL), (rs, row) -> {
            boolean paid = rs.getBoolean("paid");
            var due = rs.getBigDecimal("pay_price");
            var tendered = rs.getBigDecimal("tendered");
            // Đơn tách tiền: từng lần thu có tiền khách đưa và thu ngân riêng, ghi ở danh sách payments.
            var collected = rs.getBigDecimal("collected_price");
            return new Slip(rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"), kind, earlier, now,
                    rs.getString("shop_name"), rs.getString("address"), rs.getString("mobile"),
                    GuestOrderScope.placeLabel(rs.getString("table_label"), rs.getString("service_mode")),
                    rs.getObject("create_time", LocalDateTime.class), lines, money(rs.getBigDecimal("total_price")),
                    money(rs.getBigDecimal("coupon_price")), money(due), paymentStatus(paid, rs.getInt("refund_status"), collected != null),
                    paid ? rs.getString("pay_type") : null, paid ? rs.getObject("pay_time", LocalDateTime.class) : null,
                    money(tendered), tendered == null ? null : money(tendered.subtract(due)), rs.getString("nickname"),
                    money(collected), collected == null ? null : money(due.subtract(collected)), parts.isEmpty() ? null : parts,
                    refunds.isEmpty() ? null : money(rs.getBigDecimal("refund_price")), refunds.isEmpty() ? null : refunds);
        }, orderId);
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.toBigIntegerExact().toString();
    }

    /** Tạm tính khi chưa thu, đã thu một phần, đã thu đủ, hoặc đơn đã hủy. */
    public enum Kind { PROVISIONAL, PARTIAL, PAID, CANCELED }

    public record Line(String name, List<String> options, String note, int quantity, String unitPrice, String lineTotal) {}

    /**
     * {@code earlierPrints} là số lần đã in cùng loại phiếu trước đó: lớn hơn 0 thì đây là bản in lại.
     * {@code collected}, {@code remaining} và {@code payments} chỉ có khi đơn được tách tiền.
     * {@code refunded} và {@code refunds} chỉ có khi đã hoàn từng món. {@code refunded} gồm cả khoản hoàn khi hủy đơn.
     */
    public record Slip(Long id, String orderId, Long numberId, Kind kind, long earlierPrints, LocalDateTime printedAt,
                       String shopName, String shopAddress, String shopPhone, String place, LocalDateTime createTime,
                       List<Line> items, String subtotal, String discount, String total, String paymentStatus,
                       String paymentMethod, LocalDateTime paidAt, String tendered, String change, String cashier,
                       @JsonInclude(JsonInclude.Include.NON_NULL) String collected,
                       @JsonInclude(JsonInclude.Include.NON_NULL) String remaining,
                       @JsonInclude(JsonInclude.Include.NON_NULL) List<SplitPaymentService.PaymentView> payments,
                       @JsonInclude(JsonInclude.Include.NON_NULL) String refunded,
                       @JsonInclude(JsonInclude.Include.NON_NULL) List<PartialRefundService.RefundView> refunds) {}
}
