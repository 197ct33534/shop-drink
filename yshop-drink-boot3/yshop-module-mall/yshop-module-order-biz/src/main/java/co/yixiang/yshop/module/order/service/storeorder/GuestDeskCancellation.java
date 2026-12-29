package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.paymentStatus;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.preparationStatus;

@Service
@RequiredArgsConstructor
public class GuestDeskCancellation {
    /** Trả mỗi người theo đúng cách người đó đã trả, dùng cho đơn thu nhiều lần. */
    public static final String AS_PAID = "as_paid";
    /** Đầu khóa bút toán của một lần hoàn từng món, xem {@link PartialRefundService}. */
    static final String RETURN_KEY = "return:";
    private static final int CANCELED = -2;
    private static final String VIETQR = PayTypeEnum.VIETQR_SIMULATED.getValue();
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn.");
    private static final ErrorCode CANCEL_UNAVAILABLE = new ErrorCode(409, "Không thể hủy đơn này.");
    private static final ErrorCode STALE_ORDER = new ErrorCode(409, "Trạng thái đơn đã thay đổi. Vui lòng tải lại đơn trước khi hủy.");

    private static final ErrorCode NOTHING_TO_REFUND = new ErrorCode(400, "Đơn này không có khoản hoàn tại quầy.");
    private static final ErrorCode REFUND_UNAVAILABLE = new ErrorCode(409, "Đơn này không có khoản đang chờ hoàn tại quầy.");
    private static final ErrorCode REFUND_AMOUNT = new ErrorCode(409, "Số tiền hoàn phải khớp số tiền còn phải trả khách.");
    private static final ErrorCode CHOOSE_METHOD = new ErrorCode(409, "Đơn này đã hoàn một phần. Hãy chọn trả phần còn lại bằng tiền mặt hoặc chuyển khoản.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final OpenShift openShift;
    private final OrderStock stock;

    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót khoản người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result cancel(Long orderId, Long requestedShop, String reason, String expectedPaymentStatus,
                         String expectedCollected, String expectedRefunded, String expectedPreparationStatus, String refundMethod) {
        return cancel(orderId, requestedShop, reason, expectedPaymentStatus, expectedCollected, expectedRefunded,
                expectedPreparationStatus, refundMethod, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result cancelDelivery(Long orderId, Long requestedShop, String reason, String expectedPaymentStatus,
                                 String expectedPreparationStatus, String refundMethod) {
        return cancel(orderId, requestedShop, reason, expectedPaymentStatus, null, null, expectedPreparationStatus, refundMethod,
                true);
    }

    /**
     * {@code refundMethod} là lời xác nhận của nhân viên: đã trả tiền cho khách bằng cách đó.
     * Để trống khi chưa trả. Đơn đã thu khi đó chờ {@link #refund}, sổ quầy chưa ghi khoản hoàn.
     * {@code expectedCollected} là số đã thu nhân viên đang thấy ở đơn thu dở. Người khác vừa thu thêm thì từ chối,
     * nếu không sổ sẽ ghi hoàn nhiều hơn số tiền đã đưa cho khách. {@code expectedRefunded} là tổng đã hoàn từng món đang thấy,
     * vì khi hủy chỉ trả phần chưa hoàn.
     */
    private Result cancel(Long orderId, Long requestedShop, String reason, String expectedPaymentStatus,
                          String expectedCollected, String expectedRefunded, String expectedPreparationStatus, String refundMethod,
                          boolean delivery) {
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
                SELECT status, paid, refund_status, pay_type, collected_price, refund_price
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0
                  AND %s
                  AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(scope), (rs, row) -> new Order(rs.getInt("status"), rs.getBoolean("paid"),
                rs.getInt("refund_status"), rs.getString("pay_type"), rs.getBigDecimal("collected_price"),
                rs.getBigDecimal("refund_price")), orderId, shopId);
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
                || order.returned().signum() > 0
                && (expectedRefunded == null || order.returned().compareTo(new BigDecimal(expectedRefunded)) != 0)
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
        var refunds = refundStatus == 2 ? refunds(captures, order.returned(), refundMethod) : List.<Entry>of();
        BigDecimal returned = total(refunds);
        if (refundStatus == 2) {
            recordRefund(orderId, shopId, actorId, refunds, now);
        }
        // Chưa pha thì món chưa dùng tới nguyên liệu, trả lại tồn dù đơn đã thu tiền hay chưa.
        boolean restocked = order.status() == 0 && stock.restore(orderId, shopId);
        if (jdbc.update("""
                UPDATE yshop_store_order
                SET status=?, refund_status=?, refund_price=refund_price+?, update_time=?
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
     * Luôn hoàn hết phần chưa hoàn trong một lần, nên tổng hoàn không vượt tổng thu.
     */
    private Result refund(Long orderId, Long requestedShop, String amount, String refundMethod, boolean delivery) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        var orders = jdbc.query("""
                SELECT status, paid, refund_status, pay_type, collected_price, refund_price
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0 AND %s AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(delivery ? GuestOrderScope.DELIVERY : GuestOrderScope.DESK), (rs, row) -> new Order(
                rs.getInt("status"), rs.getBoolean("paid"), rs.getInt("refund_status"), rs.getString("pay_type"),
                rs.getBigDecimal("collected_price"), rs.getBigDecimal("refund_price")), orderId, shopId);
        if (orders.isEmpty()) {
            throw exception(ORDER_UNAVAILABLE);
        }
        var order = orders.get(0);
        if (order.status() != CANCELED || order.refundStatus() == 0 || VIETQR.equals(order.payType())) {
            throw exception(REFUND_UNAVAILABLE);
        }
        var captures = captures(orderId, shopId, order.collected());
        // Đơn có thể đã hoàn từng món trước khi hủy. Lần này chỉ trả phần còn lại.
        var refunds = refunds(captures, total(entries(orderId, shopId, "REFUND").stream().filter(Entry::partial).toList()), refundMethod);
        if (total(refunds).compareTo(new BigDecimal(amount)) != 0) {
            throw exception(REFUND_AMOUNT);
        }
        if (order.refundStatus() == 2) {
            var saved = result(orderId);
            if (!byMethod(refunds).equals(byMethod(entries(orderId, shopId, "REFUND").stream().filter(entry -> !entry.partial()).toList()))) {
                throw exception(new ErrorCode(409, "Đơn này đã được hoàn bằng "
                        + PayTypeEnum.describe(saved.refundMethod()).toLowerCase() + "."));
            }
            return saved;
        }
        var now = LocalDateTime.now().withNano(0);
        recordRefund(orderId, shopId, actorId, refunds, now);
        if (jdbc.update("""
                UPDATE yshop_store_order SET refund_status=2, refund_price=refund_price+?, update_time=?
                WHERE id=? AND shop_id=? AND refund_status=1
                """, total(refunds), now, orderId, shopId) != 1) {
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

    /**
     * Một khoản cho phần chưa hoàn của đơn, hoặc với {@link #AS_PAID} mỗi lần thu một khoản cùng phương thức: 'capture:2' thành
     * 'refund:2'. Đơn thu nhiều lần đã hoàn từng món thì không tự chia phần còn lại theo từng người.
     */
    private static List<Entry> refunds(List<Entry> captures, BigDecimal returned, String method) {
        if (returned.signum() > 0 && AS_PAID.equals(method)) {
            throw exception(CHOOSE_METHOD);
        }
        return AS_PAID.equals(method) ? captures.stream()
                .map(entry -> new Entry(entry.key().replace("capture", "refund"), entry.method(), entry.amount())).toList()
                : List.of(new Entry("refund", method, total(captures).subtract(returned)));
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

    private Result result(Long orderId) {
        return jdbc.query("""
                SELECT log.reason, log.canceled_at, log.restocked, orders.refund_status, orders.refund_price, %s
                FROM yshop_store_guest_cancel_log log
                JOIN yshop_store_order orders ON orders.id=log.order_id
                WHERE log.order_id=?
                """.formatted(GuestOrderScope.cancelRefund("log.order_id")), (rs, row) -> new Result(orderId, "CANCELED", paymentStatus(false, rs.getInt("refund_status")),
                rs.getBigDecimal("refund_price").toBigIntegerExact().toString(), rs.getString("refund_method"),
                rs.getObject("refund_time", LocalDateTime.class), rs.getObject("canceled_at", LocalDateTime.class),
                rs.getString("reason"), rs.getBoolean("restocked")), orderId)
                .stream().findFirst().orElseThrow(() -> exception(CANCEL_UNAVAILABLE));
    }

    private record Order(int status, boolean paid, int refundStatus, String payType, BigDecimal collected, BigDecimal returned) {}

    private record Entry(String key, String method, BigDecimal amount) {
        /** Khoản hoàn từng món, có trước khi hủy đơn. */
        boolean partial() {
            return key.startsWith(RETURN_KEY);
        }
    }

    /**
     * {@code refundMethod} và {@code refundedAt} để trống tới khi quầy ghi nhận đã trả tiền cho khách.
     * {@code refundMethod} là mixed khi đã trả bằng nhiều cách. {@code refundedAmount} là tổng đã trả khách, gồm cả phần hoàn từng
     * món trước khi hủy.
     */
    public record Result(Long id, String preparationStatus, String paymentStatus, String refundedAmount,
                         String refundMethod, LocalDateTime refundedAt,
                         LocalDateTime canceledAt, String reason, boolean restocked) {}
}
