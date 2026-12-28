package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class GuestDeskCash {
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn.");
    private static final ErrorCode INVALID_AMOUNT = new ErrorCode(409, "Số tiền thu phải khớp số tiền của đơn.");
    private static final ErrorCode PARTIAL_AMOUNT = new ErrorCode(409, "Đơn đã thu một phần, còn phải thu {} ₫. Vui lòng tải lại đơn.");
    private static final ErrorCode CAPTURE_UNAVAILABLE = new ErrorCode(409, "Không thể ghi nhận thu tiền cho đơn này.");
    private static final ErrorCode GROUP_UNAVAILABLE = new ErrorCode(409, "Có đơn không còn chờ thu tiền. Chưa đơn nào được ghi, vui lòng tải lại bàn.");
    private static final ErrorCode GROUP_PAID = new ErrorCode(409, "Đơn #{} vừa được thu. Chưa đơn nào khác được ghi, vui lòng tải lại bàn.");
    private static final ErrorCode TENDERED_SHORT = new ErrorCode(400, "Số tiền khách đưa chưa đủ.");
    private static final ErrorCode INVALID_SHIFT = new ErrorCode(400, "Khoảng đối soát phải lớn hơn 0 và không quá 24 giờ.");

    /** Người thu của khoản payOS tự báo, không trùng mã nhân viên nào. */
    static final Long AUTOMATIC = 0L;
    private static final List<String> SOURCES = List.of("QR", "COUNTER", "WEB");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final OpenShift openShift;
    private final OrderPayments payments;

    private final PayosChannels payos;

    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót khoản người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Capture capture(Long orderId, Long requestedShop, String amount, String tendered, PayTypeEnum method) {
        return capture(orderId, requestedShop, amount, tendered, method, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Capture captureDelivery(Long orderId, Long requestedShop, String amount, String tendered, PayTypeEnum method) {
        return capture(orderId, requestedShop, amount, tendered, method, true);
    }

    /**
     * {@code tendered} là tiền khách đưa, chỉ có khi trả tiền mặt. Doanh thu luôn ghi theo số tiền của đơn.
     * Đơn đã thu một phần thì chỉ nhận đúng số còn lại.
     */
    private Capture capture(Long orderId, Long requestedShop, String amount, String tendered, PayTypeEnum method,
                            boolean delivery) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }

        String scope = delivery ? GuestOrderScope.DELIVERY : GuestOrderScope.DESK;
        var order = lock(orderId, shopId, scope);
        if (order == null) {
            throw exception(delivery ? new ErrorCode(404, "Không tìm thấy đơn giao hàng chờ thu tiền.") : ORDER_UNAVAILABLE);
        }
        var received = new BigDecimal(amount);
        // Đơn tách tiền đã thu đủ: so với lần thu cuối, để gửi lại sau khi mất phản hồi vẫn nhận kết quả cũ.
        var due = order.paid() && order.split() ? lastCapture(orderId).amount() : order.due().toBigIntegerExact().toString();
        if (received.compareTo(new BigDecimal(due)) != 0) {
            throw order.paid() || !order.split() ? exception(INVALID_AMOUNT) : exception(PARTIAL_AMOUNT, due);
        }
        var handed = tendered == null ? null : new BigDecimal(tendered);
        if (handed != null && handed.compareTo(received) < 0) {
            throw exception(TENDERED_SHORT);
        }
        if (order.closed()) {
            throw exception(CAPTURE_UNAVAILABLE);
        }

        if (order.paid()) {
            // All captures use the order lock. Recover the persisted time on a same-amount retry.
            var captured = lastCapture(orderId);
            if (!method.getValue().equals(captured.paymentMethod())) {
                throw exception(new ErrorCode(409, "Đơn này đã được thu bằng "
                        + PayTypeEnum.describe(captured.paymentMethod()).toLowerCase() + "."));
            }
            return captured;
        }

        var now = LocalDateTime.now().withNano(0);
        record(order, shopId, actorId, handed, method, now, openShift.lock(shopId), null);
        return Capture.of(orderId, received, handed, method.getValue(), now);
    }

    private Capture lastCapture(Long orderId) {
        return jdbc.query("""
                SELECT method, amount, tendered, occurred_at FROM yshop_store_guest_cash_ledger
                WHERE order_id=? AND event_type='CAPTURE' ORDER BY id DESC LIMIT 1
                """, (rs, row) -> Capture.of(orderId, rs.getBigDecimal("amount"),
                rs.getBigDecimal("tendered"), rs.getString("method"),
                rs.getObject("occurred_at", LocalDateTime.class)), orderId)
                .stream().findFirst().orElseThrow(() -> exception(CAPTURE_UNAVAILABLE));
    }

    /**
     * Khóa các đơn sắp thu chung, theo thứ tự mã đơn. Báo lỗi nếu có đơn không còn chờ thu, để không đơn nào bị ghi.
     * Nơi gọi giữ giao dịch READ_COMMITTED và khóa bàn trước.
     */
    List<DueOrder> lockUnpaid(Long shopId, List<Long> orderIds) {
        return orderIds.stream().sorted().map(id -> {
            var order = lock(id, shopId, GuestOrderScope.DESK);
            if (order == null || order.closed()) {
                throw exception(GROUP_UNAVAILABLE);
            }
            if (order.paid()) {
                throw exception(GROUP_PAID, order.numberId());
            }
            return order;
        }).toList();
    }

    /** Mỗi đơn gốc một bút toán, đơn đã thu một phần thì ghi phần còn lại. Tiền khách đưa là của cả nhóm nên nằm ở lần thu chung, không chia về từng đơn. */
    void captureGroup(Long tablePaymentId, Long shopId, Long actorId, List<DueOrder> orders, PayTypeEnum method, LocalDateTime now) {
        Long shiftId = openShift.lock(shopId);
        orders.forEach(order -> record(order, shopId, actorId, null, method, now, shiftId, tablePaymentId));
    }

    /** Thu một phần của đơn đã khóa bằng {@link #lock}. Nơi gọi đã kiểm tra phần này còn chưa trả. */
    void capturePart(DueOrder order, Long shopId, Long actorId, OrderPayments.Part part, BigDecimal tendered,
                     PayTypeEnum method, LocalDateTime now) {
        recordPart(order, shopId, actorId, part, tendered, method, now, openShift.lock(shopId), null);
    }

    /** Khoản chuyển đủ tiền do payOS báo. Không có nhân viên thao tác nên ghi {@link #AUTOMATIC}. */
    void captureAutomatic(DueOrder order, Long shopId, LocalDateTime now) {
        record(order, shopId, AUTOMATIC, null, PayTypeEnum.BANK_TRANSFER, now, openShift.lock(shopId), null);
    }

    /**
     * Tính một khoản chuyển khoản đã nhận vào đơn, theo số tiền chứ không theo món, và trả về mã bút toán.
     * Chưa đủ thì đơn thành thu một phần. {@code amount} không vượt số còn phải thu.
     */
    Long captureReceived(DueOrder order, Long shopId, Long actorId, BigDecimal amount, LocalDateTime now) {
        Long shiftId = openShift.lock(shopId);
        if (amount.compareTo(order.due()) == 0) {
            record(order, shopId, actorId, null, PayTypeEnum.BANK_TRANSFER, now, shiftId, null);
        } else {
            recordPart(order, shopId, actorId, new OrderPayments.Part(Map.of(), amount, amount, null, null), null,
                    PayTypeEnum.BANK_TRANSFER, now, shiftId, null);
        }
        return jdbc.queryForObject("SELECT MAX(id) FROM yshop_store_guest_cash_ledger WHERE order_id=? AND event_type='CAPTURE'",
                Long.class, order.id());
    }

    DueOrder lock(Long orderId, Long shopId, String scope) {
        return jdbc.query("""
                SELECT id, number_id, pay_price, collected_price, paid, status, refund_status
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0
                  AND %s
                  AND currency='VND' AND pay_type IN ('cash', 'bank_transfer', 'mixed') AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(scope), (rs, row) -> new DueOrder(rs.getLong("id"), rs.getLong("number_id"),
                rs.getBigDecimal("pay_price"), rs.getBigDecimal("collected_price"), rs.getBoolean("paid"), rs.getInt("status"), rs.getInt("refund_status")),
                orderId, shopId).stream().findFirst().orElse(null);
    }

    /** Thu hết số còn lại của đơn. */
    private void record(DueOrder order, Long shopId, Long actorId, BigDecimal tendered, PayTypeEnum method,
                        LocalDateTime now, Long shiftId, Long tablePaymentId) {
        if (order.split()) {
            recordPart(order, shopId, actorId, payments.rest(order.id(), order.due()), tendered, method, now, shiftId, tablePaymentId);
            return;
        }
        if (jdbc.update("""
                UPDATE yshop_store_order SET paid=1, pay_type=?, pay_time=?, update_time=?
                WHERE id=? AND shop_id=? AND paid=0
                """, method.getValue(), now, now, order.id(), shopId) != 1) {
            throw exception(CAPTURE_UNAVAILABLE);
        }
        ledger(order.id(), shopId, actorId, "capture", order.due(), tendered, method, now, shiftId, tablePaymentId);
    }

    /** Đơn chỉ thành đã thu khi các phần cộng lại đủ tiền. Trước đó pay_type là mixed vì chưa biết các phần sau trả bằng gì. */
    private void recordPart(DueOrder order, Long shopId, Long actorId, OrderPayments.Part part, BigDecimal tendered,
                            PayTypeEnum method, LocalDateTime now, Long shiftId, Long tablePaymentId) {
        int seq = payments.add(order.id(), actorId, part, method, tendered, now);
        var collected = order.collectedAmount().add(part.amount());
        boolean paid = collected.compareTo(order.total()) == 0;
        if (jdbc.update("""
                UPDATE yshop_store_order SET paid=?, pay_type=?, pay_time=?, collected_price=?, update_time=?
                WHERE id=? AND shop_id=? AND paid=0
                """, paid, paid ? payments.method(order.id()) : PayTypeEnum.MIXED.getValue(), paid ? now : null, collected, now,
                order.id(), shopId) != 1) {
            throw exception(CAPTURE_UNAVAILABLE);
        }
        ledger(order.id(), shopId, actorId, "capture:" + seq, part.amount(), tendered, method, now, shiftId, tablePaymentId);
    }

    private void ledger(Long orderId, Long shopId, Long actorId, String eventKey, BigDecimal amount, BigDecimal tendered,
                        PayTypeEnum method, LocalDateTime now, Long shiftId, Long tablePaymentId) {
        jdbc.update("""
                INSERT INTO yshop_store_guest_cash_ledger
                    (order_id, shop_id, actor_id, event_type, method, event_key, currency, amount, tendered, occurred_at,
                     shift_id, table_payment_id)
                VALUES (?, ?, ?, 'CAPTURE', ?, ?, 'VND', ?, ?, ?, ?, ?)
                """, orderId, shopId, actorId, method.getValue(), eventKey, amount, tendered, now, shiftId, tablePaymentId);
    }

    /** {@code collected} để trống với đơn chưa từng tách tiền. */
    record DueOrder(Long id, Long numberId, BigDecimal total, BigDecimal collected, boolean paid, int status, int refundStatus) {
        boolean split() {
            return collected != null;
        }

        BigDecimal collectedAmount() {
            return split() ? collected : BigDecimal.ZERO;
        }

        /** Số còn phải thu. */
        BigDecimal due() {
            return total.subtract(collectedAmount());
        }

        boolean closed() {
            return status < 0 || refundStatus != 0;
        }
    }

    /** {@code tendered} và {@code change} để trống khi thu ngân không nhập tiền khách đưa. */
    public record Capture(Long id, String currency, String amount, String tendered, String change,
                          String paymentStatus, String paymentMethod, LocalDateTime paidAt) {
        private static Capture of(Long id, BigDecimal amount, BigDecimal tendered, String method, LocalDateTime paidAt) {
            return new Capture(id, "VND", amount.toBigIntegerExact().toString(),
                    tendered == null ? null : tendered.toBigIntegerExact().toString(),
                    tendered == null ? null : tendered.subtract(amount).toBigIntegerExact().toString(),
                    "PAID", method, paidAt);
        }
    }

    @Transactional(readOnly = true)
    public Shift reconcile(Long requestedShop, LocalDateTime from, LocalDateTime to) {
        Long shopId = guestOrders.requireShop(requestedShop);
        if (!to.isAfter(from) || Duration.between(from, to).compareTo(Duration.ofHours(24)) > 0) {
            throw exception(INVALID_SHIFT);
        }
        return totals(shopId, from, to, "l.shop_id=? AND l.occurred_at>=? AND l.occurred_at<?", shopId, from, to);
    }

    /** Các khoản gắn với một ca. Lấy theo mã ca chứ không theo giờ, nên khớp với số đã chốt. */
    Shift shiftTotals(Long shiftId, Long shopId, LocalDateTime from, LocalDateTime to) {
        return totals(shopId, from, to, "l.shift_id=?", shiftId);
    }

    private Shift totals(Long shopId, LocalDateTime from, LocalDateTime to, String condition, Object... parameters) {
        var vietQr = "off".equals(payos.mode()) ? null : reconcileVietQr(shopId, from, to);
        var entries = jdbc.query("""
                SELECT %s AS source, l.method,
                       COALESCE(SUM(CASE WHEN l.event_type='CAPTURE' THEN l.amount END),0) AS gross,
                       COALESCE(SUM(CASE WHEN l.event_type='REFUND' THEN l.amount END),0) AS refunded,
                       COUNT(CASE WHEN l.event_type='CAPTURE' THEN 1 END) AS capture_count,
                       COUNT(CASE WHEN l.event_type='REFUND' THEN 1 END) AS refund_count
                FROM yshop_store_guest_cash_ledger l
                LEFT JOIN yshop_store_order o ON o.id=l.order_id
                WHERE %s AND l.currency='VND'
                GROUP BY source, l.method
                """.formatted(GuestOrderScope.SOURCE, condition), (rs, row) -> new Entry(rs.getString("source"),
                rs.getString("method"), rs.getBigDecimal("gross").toBigIntegerExact(),
                rs.getBigDecimal("refunded").toBigIntegerExact(),
                rs.getLong("capture_count"), rs.getLong("refund_count")), parameters);
        // Các số ở cấp ngoài chỉ là tiền mặt, để thu ngân so thẳng với tiền đếm trong két.
        var cash = totals(entries, null, PayTypeEnum.CASH);
        // Cộng từ cùng các dòng trên nên tổng theo nguồn luôn khớp tổng của ca.
        var sources = SOURCES.stream().filter(source -> entries.stream().anyMatch(entry -> source.equals(entry.source())))
                .map(source -> new SourceTotals(source, totals(entries, source, PayTypeEnum.CASH),
                        totals(entries, source, PayTypeEnum.BANK_TRANSFER))).toList();
        return new Shift(shopId, from, to, "VND", cash.gross(), cash.refund(), cash.net(),
                cash.captureCount(), cash.refundCount(),
                totals(entries, null, PayTypeEnum.BANK_TRANSFER), sources, vietQr);
    }

    private static Totals totals(List<Entry> entries, String source, PayTypeEnum method) {
        var gross = BigInteger.ZERO;
        var refund = BigInteger.ZERO;
        long captures = 0;
        long refunds = 0;
        for (var entry : entries) {
            if (method.getValue().equals(entry.method()) && (source == null || source.equals(entry.source()))) {
                gross = gross.add(entry.gross());
                refund = refund.add(entry.refund());
                captures += entry.captureCount();
                refunds += entry.refundCount();
            }
        }
        return new Totals(gross.toString(), refund.toString(), gross.subtract(refund).toString(), captures, refunds);
    }

    private record Entry(String source, String method, BigInteger gross, BigInteger refund,
                         long captureCount, long refundCount) {}

    private VietQrShift reconcileVietQr(Long shopId, LocalDateTime from, LocalDateTime to) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(CASE WHEN outcome='SETTLED' AND provider='SIMULATED' THEN amount END),0) AS settled_amount,
                       COUNT(CASE WHEN outcome='SETTLED' AND provider='SIMULATED' THEN 1 END) AS settled_count,
                       COALESCE(SUM(CASE WHEN outcome='REVIEW' THEN amount END),0) AS review_amount,
                       COUNT(CASE WHEN outcome='REVIEW' THEN 1 END) AS review_count
                FROM yshop_store_guest_vietqr_event
                WHERE shop_id=? AND currency='VND' AND received_at>=? AND received_at<?
                """, (rs, row) -> new VietQrShift(rs.getBigDecimal("settled_amount").toBigIntegerExact().toString(),
                rs.getLong("settled_count"), rs.getBigDecimal("review_amount").toBigIntegerExact().toString(),
                rs.getLong("review_count"), PayosChannels.SIMULATED.equals(payos.mode())), shopId, from, to);
    }

    public record Shift(Long shopId, LocalDateTime from, LocalDateTime to, String currency,
                        String gross, String refund, String net, long captureCount, long refundCount,
                        Totals transfer, List<SourceTotals> sources,
                        @JsonInclude(JsonInclude.Include.NON_NULL) VietQrShift vietQr) {}

    /** Tiền ghi trong sổ quầy theo nguồn đơn: QR, COUNTER, WEB. Không gồm VietQR. */
    public record SourceTotals(String source, Totals cash, Totals transfer) {}

    public record Totals(String gross, String refund, String net, long captureCount, long refundCount) {}

    /** {@code settled} chỉ gồm tiền mô phỏng. Tiền payOS đã nằm trong chuyển khoản của sổ quầy. */
    public record VietQrShift(String settled, long settledCount, String review, long reviewCount,
                             boolean simulated) {}
}
