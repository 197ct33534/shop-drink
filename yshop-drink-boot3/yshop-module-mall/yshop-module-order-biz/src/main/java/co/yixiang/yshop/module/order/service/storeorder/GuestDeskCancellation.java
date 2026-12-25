package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import co.yixiang.yshop.module.product.enums.product.DefaultOption;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.hasDefaultSku;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.preparationStatus;

@Service
@RequiredArgsConstructor
public class GuestDeskCancellation {
    private static final int CANCELED = -2;
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn tại bàn.");
    private static final ErrorCode CANCEL_UNAVAILABLE = new ErrorCode(409, "Không thể hủy đơn tại bàn này.");
    private static final ErrorCode STALE_ORDER = new ErrorCode(409, "Trạng thái đơn đã thay đổi. Vui lòng tải lại đơn trước khi hủy.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;

    @Transactional
    public Result cancel(Long orderId, Long requestedShop, String reason,
                         String expectedPaymentStatus, String expectedPreparationStatus) {
        return cancel(orderId, requestedShop, reason, expectedPaymentStatus, expectedPreparationStatus, false);
    }

    @Transactional
    public Result cancelDelivery(Long orderId, Long requestedShop, String reason,
                                 String expectedPaymentStatus, String expectedPreparationStatus) {
        return cancel(orderId, requestedShop, reason, expectedPaymentStatus, expectedPreparationStatus, true);
    }

    private Result cancel(Long orderId, Long requestedShop, String reason,
                          String expectedPaymentStatus, String expectedPreparationStatus, boolean delivery) {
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
        String scope = (delivery ? "order_type='takeout' AND guest_delivery_request_key IS NOT NULL"
                : "guest_table_id IS NOT NULL") + " AND pay_type IN ('cash', 'bank_transfer', 'vietqr_simulated')";
        var orders = jdbc.query("""
                SELECT status, paid, refund_status, pay_type
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0
                  AND %s
                  AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(scope), (rs, row) -> new Order(rs.getInt("status"), rs.getBoolean("paid"),
                rs.getInt("refund_status"), rs.getString("pay_type")), orderId, shopId);
        if (orders.isEmpty()) {
            throw exception(delivery ? new ErrorCode(404, "Không tìm thấy đơn giao hàng.") : ORDER_UNAVAILABLE);
        }
        var order = orders.get(0);
        if (order.status() == CANCELED) {
            return auditResult(orderId, normalizedReason);
        }
        if (order.status() < 0 || order.status() > 3 || order.refundStatus() != 0) {
            throw exception(CANCEL_UNAVAILABLE);
        }
        if (!expectedPaymentStatus.equals(order.paid() ? "PAID" : "UNPAID")
                || !expectedPreparationStatus.equals(preparationStatus(order.status()))) {
            throw exception(STALE_ORDER);
        }

        var now = LocalDateTime.now().withNano(0);
        boolean refundReview = order.paid() && "vietqr_simulated".equals(order.payType());
        int refundStatus = refundReview ? 1 : order.paid() ? 2 : 0;
        BigDecimal returned = refundStatus == 2 ? refund(orderId, shopId, actorId, now) : BigDecimal.ZERO;
        boolean restocked = order.status() == 0 && !order.paid();
        if (restocked) {
            restoreStock(orderId, shopId);
        }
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
        return result(orderId, refundStatus, returned, now, normalizedReason);
    }

    private Result auditResult(Long orderId, String reason) {
        return jdbc.query("""
                SELECT log.reason, log.refunded_amount, log.canceled_at, orders.refund_status
                FROM yshop_store_guest_cancel_log log
                JOIN yshop_store_order orders ON orders.id=log.order_id
                WHERE log.order_id=?
                """, (rs, row) -> {
            if (!reason.equals(rs.getString("reason"))) {
                throw exception(CANCEL_UNAVAILABLE);
            }
            return result(orderId, rs.getInt("refund_status"), rs.getBigDecimal("refunded_amount"),
                    rs.getObject("canceled_at", LocalDateTime.class), reason);
        }, orderId).stream().findFirst().orElseThrow(() -> exception(CANCEL_UNAVAILABLE));
    }

    private BigDecimal refund(Long orderId, Long shopId, Long actorId, LocalDateTime now) {
        var captures = jdbc.query("""
                SELECT method, amount FROM yshop_store_guest_cash_ledger
                WHERE order_id=? AND shop_id=? AND event_key='capture'
                  AND event_type='CAPTURE' AND currency='VND'
                """, (rs, row) -> new Captured(rs.getString("method"), rs.getBigDecimal("amount")), orderId, shopId);
        if (captures.size() != 1) {
            throw exception(CANCEL_UNAVAILABLE);
        }
        // Tiền thu bằng phương thức nào thì ghi hoàn bằng phương thức đó để ca không lệch.
        var captured = captures.get(0);
        jdbc.update("""
                INSERT INTO yshop_store_guest_cash_ledger
                    (order_id, shop_id, actor_id, event_type, method, event_key, currency, amount, occurred_at)
                VALUES (?, ?, ?, 'REFUND', ?, 'refund', 'VND', ?, ?)
                """, orderId, shopId, actorId, captured.method(), captured.amount(), now);
        return captured.amount();
    }

    private void restoreStock(Long orderId, Long shopId) {
        var lines = jdbc.query("""
                SELECT product_id, number, cart_info FROM yshop_store_order_cart_info WHERE oid=?
                """, (rs, row) -> {
            var snapshot = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
            if (snapshot == null || snapshot.sku() == null) {
                throw exception(CANCEL_UNAVAILABLE);
            }
            return new ReservedLine(rs.getLong("product_id"), rs.getInt("number"), snapshot.sku());
        }, orderId).stream().sorted(Comparator.comparing(ReservedLine::productId)
                .thenComparing(ReservedLine::sku)).toList();
        if (lines.isEmpty()) {
            throw exception(CANCEL_UNAVAILABLE);
        }
        for (var line : lines) {
            if (line.quantity() <= 0 || jdbc.update("""
                    UPDATE yshop_store_product SET stock=stock+?, sales=sales-?
                    WHERE id=? AND shop_id=? AND sales>=?
                    """, line.quantity(), line.quantity(), line.productId(), shopId, line.quantity()) != 1) {
                throw exception(CANCEL_UNAVAILABLE);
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
                throw exception(CANCEL_UNAVAILABLE);
            }
        }
    }

    private static Result result(Long id, int refundStatus, BigDecimal returned, LocalDateTime now, String reason) {
        String paymentStatus = switch (refundStatus) {
            case 2 -> "REFUNDED";
            case 1 -> "REFUND_REVIEW";
            default -> "UNPAID";
        };
        return new Result(id, "CANCELED", paymentStatus,
                returned.toBigIntegerExact().toString(), now, reason);
    }

    private record Order(int status, boolean paid, int refundStatus, String payType) {}
    private record Captured(String method, BigDecimal amount) {}
    private record ReservedLine(Long productId, int quantity, String sku) {}

    public record Result(Long id, String preparationStatus, String paymentStatus, String refundedAmount,
                         LocalDateTime canceledAt, String reason) {}
}
