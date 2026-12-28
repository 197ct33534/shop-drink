package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class GuestVietQrReview {
    private static final ErrorCode NOT_FOUND = new ErrorCode(404, "Không tìm thấy giao dịch cần rà soát.");
    private static final ErrorCode ALREADY_REVIEWED = new ErrorCode(409, "Giao dịch đã được ghi nhận rà soát.");
    private static final ErrorCode REASON_REQUIRED = new ErrorCode(400, "Nhập lý do rà soát từ 1 đến 200 ký tự.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;

    public PageResult<ReviewRow> list(Long requestedShop, Boolean reviewed, PageParam page) {
        Long shopId = guestOrders.requireShop(requestedShop);
        String from = """
                FROM yshop_store_guest_vietqr_event e
                LEFT JOIN yshop_store_guest_vietqr_review r ON r.event_id=e.id
                WHERE e.shop_id=? AND e.outcome='REVIEW'
                """;
        if (reviewed != null) {
            from += reviewed ? " AND r.event_id IS NOT NULL" : " AND r.event_id IS NULL";
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + from, Long.class, shopId);
        List<Object> parameters = new ArrayList<>();
        parameters.add(shopId);
        parameters.add(page.getPageSize());
        parameters.add((page.getPageNo() - 1L) * page.getPageSize());
        var rows = jdbc.query("""
                SELECT e.id, e.order_id, e.order_code, e.reference, e.amount,
                       IF(e.provider='PAYOS', (SELECT amount FROM yshop_store_payos_link WHERE order_code=e.order_code),
                          (SELECT amount FROM yshop_store_guest_vietqr_intent WHERE order_id=e.order_id)) AS expected_amount,
                       (SELECT number_id FROM yshop_store_order WHERE id=e.order_id) AS order_number,
                       e.currency, e.reason, e.received_at, r.reason AS review_reason,
                       r.reviewed_at
                """ + from + " ORDER BY e.id DESC LIMIT ? OFFSET ?", (rs, index) -> {
            BigDecimal amount = rs.getBigDecimal("amount");
            BigDecimal expected = rs.getBigDecimal("expected_amount");
            String reason = rs.getString("reason");
            if ("AMOUNT_MISMATCH".equals(reason) && expected != null) {
                int difference = amount.compareTo(expected);
                if (difference < 0) reason = "AMOUNT_SHORT";
                if (difference > 0) reason = "AMOUNT_OVER";
            }
            LocalDateTime reviewedAt = rs.getObject("reviewed_at", LocalDateTime.class);
            return new ReviewRow(rs.getLong("id"), rs.getObject("order_id", Long.class),
                    rs.getObject("order_number", Long.class),
                    rs.getString("order_code"), rs.getString("reference"), amount.toBigIntegerExact().toString(),
                    expected == null ? null : expected.toBigIntegerExact().toString(), rs.getString("currency"),
                    reason, rs.getObject("received_at", LocalDateTime.class), reviewedAt != null,
                    rs.getString("review_reason"), reviewedAt);
        }, parameters.toArray());
        return new PageResult<>(rows, total);
    }

    @Transactional
    public Resolution review(Long eventId, Long requestedShop, String reason) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        String note = reason.strip();
        if (note.isEmpty() || note.length() > 200 || note.codePoints().anyMatch(Character::isISOControl)) {
            throw exception(REASON_REQUIRED);
        }
        var events = jdbc.queryForList("""
                SELECT id FROM yshop_store_guest_vietqr_event
                WHERE id=? AND shop_id=? AND outcome='REVIEW'
                FOR UPDATE
                """, Long.class, eventId, shopId);
        if (events.isEmpty()) {
            throw exception(NOT_FOUND);
        }
        var previous = jdbc.query("""
                SELECT reason, reviewed_at FROM yshop_store_guest_vietqr_review WHERE event_id=? FOR UPDATE
                """, (rs, row) -> new Resolution(eventId, true, rs.getString("reason"),
                rs.getObject("reviewed_at", LocalDateTime.class)), eventId).stream().findFirst().orElse(null);
        if (previous != null) {
            if (!previous.reviewReason().equals(note)) {
                throw exception(ALREADY_REVIEWED);
            }
            return previous;
        }
        var now = LocalDateTime.now().withNano(0);
        jdbc.update("""
                INSERT INTO yshop_store_guest_vietqr_review (event_id, actor_id, reason, reviewed_at)
                VALUES (?, ?, ?, ?)
                """, eventId, actorId, note, now);
        return new Resolution(eventId, true, note, now);
    }

    /** {@code orderNumber} là số gọi món, trống khi không tra ra đơn. */
    public record ReviewRow(Long id, Long orderId, Long orderNumber, String orderCode, String reference, String amount,
                            String expectedAmount, String currency, String reason, LocalDateTime receivedAt,
                            boolean reviewed, String reviewReason, LocalDateTime reviewedAt) {}
    public record Resolution(Long id, boolean reviewed, String reviewReason, LocalDateTime reviewedAt) {}
}
