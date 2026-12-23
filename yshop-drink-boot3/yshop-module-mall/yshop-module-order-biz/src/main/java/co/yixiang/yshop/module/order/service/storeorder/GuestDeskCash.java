package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class GuestDeskCash {
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn tại bàn.");
    private static final ErrorCode INVALID_AMOUNT = new ErrorCode(409, "Số tiền thu phải khớp số tiền của đơn.");
    private static final ErrorCode CAPTURE_UNAVAILABLE = new ErrorCode(409, "Không thể ghi nhận thu tiền cho đơn này.");
    private static final ErrorCode INVALID_SHIFT = new ErrorCode(400, "Khoảng đối soát phải lớn hơn 0 và không quá 24 giờ.");

    private static final Totals NO_TOTALS = new Totals("0", "0", "0", 0, 0);

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;

    @Value("${YSHOP_GUEST_VIETQR_MODE:off}")
    private String vietQrMode;

    @Transactional
    public Capture capture(Long orderId, Long requestedShop, String amount, PayTypeEnum method) {
        return capture(orderId, requestedShop, amount, method, false);
    }

    @Transactional
    public Capture captureDelivery(Long orderId, Long requestedShop, String amount, PayTypeEnum method) {
        return capture(orderId, requestedShop, amount, method, true);
    }

    private Capture capture(Long orderId, Long requestedShop, String amount, PayTypeEnum method, boolean delivery) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }

        String scope = delivery ? "order_type='takeout' AND guest_delivery_request_key IS NOT NULL"
                : "guest_table_id IS NOT NULL";
        var orders = jdbc.query("""
                SELECT pay_price, paid, status, refund_status
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0
                  AND %s
                  AND currency='VND' AND pay_type IN ('cash', 'bank_transfer') AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(scope), (rs, row) -> new DueOrder(rs.getBigDecimal("pay_price"), rs.getBoolean("paid"),
                rs.getInt("status"), rs.getInt("refund_status")), orderId, shopId);
        if (orders.isEmpty()) {
            throw exception(delivery ? new ErrorCode(404, "Không tìm thấy đơn giao hàng chờ thu tiền.") : ORDER_UNAVAILABLE);
        }
        var order = orders.get(0);
        var received = new BigDecimal(amount);
        if (received.compareTo(order.due()) != 0) {
            throw exception(INVALID_AMOUNT);
        }
        if (order.status() < 0 || order.refundStatus() != 0) {
            throw exception(CAPTURE_UNAVAILABLE);
        }

        if (order.paid()) {
            // All captures use the order lock. Recover the persisted time on a same-amount retry.
            var captured = jdbc.query("""
                    SELECT method, amount, occurred_at FROM yshop_store_guest_cash_ledger
                    WHERE order_id=? AND event_key='capture'
                    """, (rs, row) -> new Capture(orderId, "VND",
                    rs.getBigDecimal("amount").toBigIntegerExact().toString(), "PAID", rs.getString("method"),
                    rs.getObject("occurred_at", LocalDateTime.class)), orderId)
                    .stream().findFirst().orElseThrow(() -> exception(CAPTURE_UNAVAILABLE));
            if (!method.getValue().equals(captured.paymentMethod())) {
                throw exception(new ErrorCode(409, "Đơn này đã được thu bằng "
                        + PayTypeEnum.describe(captured.paymentMethod()).toLowerCase() + "."));
            }
            return captured;
        }

        var now = LocalDateTime.now().withNano(0);
        if (jdbc.update("""
                UPDATE yshop_store_order SET paid=1, pay_type=?, pay_time=?, update_time=?
                WHERE id=? AND shop_id=? AND paid=0
                """, method.getValue(), now, now, orderId, shopId) != 1) {
            throw exception(CAPTURE_UNAVAILABLE);
        }
        jdbc.update("""
                INSERT INTO yshop_store_guest_cash_ledger
                    (order_id, shop_id, actor_id, event_type, method, event_key, currency, amount, occurred_at)
                VALUES (?, ?, ?, 'CAPTURE', ?, 'capture', 'VND', ?, ?)
                """, orderId, shopId, actorId, method.getValue(), received, now);
        return new Capture(orderId, "VND", amount, "PAID", method.getValue(), now);
    }

    private record DueOrder(BigDecimal due, boolean paid, int status, int refundStatus) {}

    public record Capture(Long id, String currency, String amount, String paymentStatus,
                          String paymentMethod, LocalDateTime paidAt) {}

    @Transactional(readOnly = true)
    public Shift reconcile(Long requestedShop, LocalDateTime from, LocalDateTime to) {
        Long shopId = guestOrders.requireShop(requestedShop);
        if (!to.isAfter(from) || Duration.between(from, to).compareTo(Duration.ofHours(24)) > 0) {
            throw exception(INVALID_SHIFT);
        }
        var vietQr = "simulated".equals(vietQrMode) ? reconcileVietQr(shopId, from, to) : null;
        var totals = jdbc.query("""
                SELECT method,
                       COALESCE(SUM(CASE WHEN event_type='CAPTURE' THEN amount END),0) AS gross,
                       COALESCE(SUM(CASE WHEN event_type='REFUND' THEN amount END),0) AS refunded,
                       COUNT(CASE WHEN event_type='CAPTURE' THEN 1 END) AS capture_count,
                       COUNT(CASE WHEN event_type='REFUND' THEN 1 END) AS refund_count
                FROM yshop_store_guest_cash_ledger
                WHERE shop_id=? AND currency='VND' AND occurred_at>=? AND occurred_at<?
                GROUP BY method
                """, rs -> {
            var byMethod = new HashMap<String, Totals>();
            while (rs.next()) {
                var gross = rs.getBigDecimal("gross").toBigIntegerExact();
                var refund = rs.getBigDecimal("refunded").toBigIntegerExact();
                byMethod.put(rs.getString("method"), new Totals(gross.toString(), refund.toString(),
                        gross.subtract(refund).toString(), rs.getLong("capture_count"), rs.getLong("refund_count")));
            }
            return byMethod;
        }, shopId, from, to);
        // Các số ở cấp ngoài chỉ là tiền mặt, để thu ngân so thẳng với tiền đếm trong két.
        var cash = totals.getOrDefault(PayTypeEnum.CASH.getValue(), NO_TOTALS);
        return new Shift(shopId, from, to, "VND", cash.gross(), cash.refund(), cash.net(),
                cash.captureCount(), cash.refundCount(),
                totals.getOrDefault(PayTypeEnum.BANK_TRANSFER.getValue(), NO_TOTALS), vietQr);
    }

    private VietQrShift reconcileVietQr(Long shopId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(CASE WHEN outcome='SETTLED' THEN amount END),0) AS settled_amount,
                       COUNT(CASE WHEN outcome='SETTLED' THEN 1 END) AS settled_count,
                       COALESCE(SUM(CASE WHEN outcome='REVIEW' THEN amount END),0) AS review_amount,
                       COUNT(CASE WHEN outcome='REVIEW' THEN 1 END) AS review_count
                FROM yshop_store_guest_vietqr_event
                WHERE shop_id=? AND currency='VND' AND received_at>=? AND received_at<?
                """, (rs, row) -> new VietQrShift(rs.getBigDecimal("settled_amount").toBigIntegerExact().toString(),
                rs.getLong("settled_count"), rs.getBigDecimal("review_amount").toBigIntegerExact().toString(),
                rs.getLong("review_count"), true), shopId, from, to);
    }

    public record Shift(Long shopId, LocalDateTime from, LocalDateTime to, String currency,
                        String gross, String refund, String net, long captureCount, long refundCount,
                        Totals transfer,
                        @JsonInclude(JsonInclude.Include.NON_NULL) VietQrShift vietQr) {}

    public record Totals(String gross, String refund, String net, long captureCount, long refundCount) {}

    public record VietQrShift(String settled, long settledCount, String review, long reviewCount,
                             boolean simulated) {}
}
