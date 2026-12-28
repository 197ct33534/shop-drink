package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskCash.DueOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/**
 * Các khoản VietQR không khớp đơn. Tiền đã vào tài khoản của quán, nhân viên quyết định tính vào đơn nào, trả lại khách,
 * hay đó là khoản đã ghi tay. Mỗi khoản xử lý một lần, riêng khoản mới chỉ ghi chú thì vẫn xử lý tiếp được.
 */
@Service
@RequiredArgsConstructor
public class GuestVietQrReview {
    private static final ErrorCode NOT_FOUND = new ErrorCode(404, "Không tìm thấy giao dịch cần rà soát.");
    private static final ErrorCode ALREADY_REVIEWED = new ErrorCode(409, "Giao dịch đã được xử lý. Tải lại danh sách để xem.");
    private static final ErrorCode REVIEWED_BY_OTHER = new ErrorCode(409,
            "{} đã xử lý khoản này trước. Nếu bạn vừa trả tiền cho khách, báo người đó ngay vì khách có thể đã nhận hai lần.");
    private static final ErrorCode REASON_REQUIRED = new ErrorCode(400, "Nhập lý do rà soát từ 1 đến 200 ký tự.");
    private static final ErrorCode NOTE_ONLY = new ErrorCode(400, "Giao dịch này chỉ ghi chú được, không tính vào sổ.");
    private static final ErrorCode INCOMPLETE = new ErrorCode(400, "Chọn đủ đơn, số tiền và cách trả lại khách.");
    private static final ErrorCode ORDER_NOT_FOUND = new ErrorCode(404, "Không tìm thấy đơn.");
    private static final ErrorCode ORDER_CLOSED = new ErrorCode(409, "Đơn này không còn chờ thu tiền. Chọn đơn khác hoặc cách xử lý khác.");
    private static final ErrorCode AMOUNT_CHANGED = new ErrorCode(409, "Đơn chỉ còn nhận được {} ₫, khác số trên màn hình. Kiểm tra lại số tiền trước khi lưu.");
    private static final ErrorCode NOT_RECORDED = new ErrorCode(409,
            "Đơn này không còn khoản chuyển khoản ghi tay nào chưa nối với giao dịch. Tải lại rồi chọn cách khác.");
    /**
     * Phần chưa nối với giao dịch nào của một khoản chuyển khoản thu ngân ghi tay. Khách có thể chuyển nhiều lần cho một khoản ghi
     * tay, hoặc chuyển dư. Ưu tiên khoản vừa đủ, không có thì khoản còn nhiều nhất.
     */
    private static final String RECORDED_BY_HAND = """
            l.amount-(SELECT COALESCE(SUM(claimed.applied_amount),0) FROM yshop_store_guest_vietqr_review claimed WHERE claimed.ledger_id=l.id) AS free
            FROM yshop_store_guest_cash_ledger l
            WHERE l.order_id=%1$s AND l.shop_id=%2$s AND l.event_type='CAPTURE' AND l.method='bank_transfer' AND l.actor_id<>0
            HAVING free>0 ORDER BY free>=%3$s DESC, IF(free>=%3$s, free, -CAST(free AS SIGNED)), l.id LIMIT 1
            """;
    /** Tiền thật mới chỉ ghi chú thì vẫn chưa có chỗ trong sổ, nên vẫn tính là chưa xử lý. */
    private static final String PENDING = """
             AND e.outcome='REVIEW' AND (r.event_id IS NULL OR r.action='NOTE' AND e.provider='PAYOS' AND e.currency='VND')
            """;
    private static final String EVENTS = """
            FROM yshop_store_guest_vietqr_event e
            LEFT JOIN yshop_store_guest_vietqr_review r ON r.event_id=e.id
            """;

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final GuestDeskCash cash;
    private final CashShiftService shifts;
    private final PayosChannels channels;

    /** Cách nhận VietQR của máy chủ và số khoản chưa xử lý ở các chi nhánh của nhân viên này. */
    @Transactional(readOnly = true)
    public Status status() {
        return new Status(channels.mode(), guestOrders.shops().stream().mapToLong(shop -> pending(jdbc, channels, shop.id())).sum());
    }

    /** Tiền payOS còn treo vẫn được đếm sau khi tắt payOS, để không khoản nào mất lối vào. */
    static long pending(JdbcTemplate jdbc, PayosChannels channels, Long shopId) {
        String real = PayosChannels.SIMULATED.equals(channels.mode()) ? "" : " AND e.provider='PAYOS'";
        return jdbc.queryForObject("SELECT COUNT(*) " + EVENTS + " WHERE e.shop_id=?" + real + PENDING, Long.class, shopId);
    }

    /** Một khoản, để màn hình biết kết quả sau khi mất phản hồi. */
    public ReviewRow item(Long eventId, Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        return rows(" WHERE e.shop_id=? AND e.id=? AND e.outcome='REVIEW'", new PageParam(), List.of(shopId, eventId)).getList()
                .stream().findFirst().orElseThrow(() -> exception(NOT_FOUND));
    }

    /** Các đơn còn phải thu để nhận tiền, đơn mới trước. {@code number} là các chữ số đầu của số gọi món. */
    public List<Payable> payable(Long requestedShop, String number) {
        Long shopId = guestOrders.requireShop(requestedShop);
        return jdbc.query("""
                SELECT id, number_id, service_mode, %s AS place, create_time, pay_price-COALESCE(collected_price,0) AS due
                FROM yshop_store_order
                WHERE shop_id=? AND uid=0 AND %s AND currency='VND' AND COALESCE(is_system_del,0)=0
                  AND paid=0 AND status>=0 AND refund_status=0 AND pay_price>COALESCE(collected_price,0)
                  AND CAST(number_id AS CHAR) LIKE CONCAT(?, '%%')
                ORDER BY id DESC LIMIT 50
                """.formatted(GuestOrderScope.SERVING_LABEL, GuestOrderScope.DESK), (rs, row) -> new Payable(rs.getLong("id"),
                rs.getLong("number_id"), GuestOrderScope.placeLabel(rs.getString("place"), rs.getString("service_mode")),
                rs.getObject("create_time", LocalDateTime.class), money(rs.getBigDecimal("due"))), shopId, number == null ? "" : number);
    }

    public PageResult<ReviewRow> list(Long requestedShop, Boolean reviewed, PageParam page) {
        Long shopId = guestOrders.requireShop(requestedShop);
        String where = " WHERE e.shop_id=?" + (reviewed == null ? " AND e.outcome='REVIEW'" : reviewed
                ? " AND e.outcome='REVIEW' AND r.event_id IS NOT NULL AND NOT (r.action='NOTE' AND e.provider='PAYOS' AND e.currency='VND')"
                : PENDING);
        return rows(where, page, List.of(shopId));
    }

    /** Mọi giao dịch payOS trong một ngày, để so với sao kê ngân hàng. Ngày tính theo lúc máy chủ nhận được. */
    @Transactional(readOnly = true)
    public Day day(Long requestedShop, LocalDate day, PageParam page) {
        Long shopId = guestOrders.requireShop(requestedShop);
        var from = day.atStartOfDay();
        var to = day.plusDays(1).atStartOfDay();
        String where = " WHERE e.shop_id=? AND e.provider='PAYOS' AND e.currency='VND' AND e.received_at>=? AND e.received_at<?";
        var summary = jdbc.queryForObject("""
                SELECT COUNT(*) AS entries, COALESCE(SUM(e.amount),0) AS received,
                       COALESCE(SUM(IF(e.outcome='SETTLED', e.amount, 0)),0) AS matched,
                       COALESCE(SUM(IF(e.outcome='REVIEW', r.applied_amount, 0)),0) AS applied,
                       COALESCE(SUM(IF(e.outcome='REVIEW', r.returned_amount, 0)),0) AS returned,
                       COALESCE(SUM(IF(e.outcome='REVIEW' AND r.action='NOTE', e.amount, 0)),0) AS noted,
                       COALESCE(SUM(IF(e.outcome='REVIEW' AND r.event_id IS NULL, e.amount, 0)),0) AS pending
                """ + EVENTS + where, (rs, row) -> new Summary(rs.getLong("entries"), money(rs.getBigDecimal("received")),
                money(rs.getBigDecimal("matched")), money(rs.getBigDecimal("applied")), money(rs.getBigDecimal("returned")),
                money(rs.getBigDecimal("noted")), money(rs.getBigDecimal("pending")), sentOut(shopId, from, to)), shopId, from, to);
        return new Day(summary, rows(where, page, List.of(shopId, from, to)));
    }

    /** Tiền quán đã ghi là chuyển trả khách trong ngày: hoàn đơn và trả lại khoản không khớp. */
    private String sentOut(Long shopId, LocalDateTime from, LocalDateTime to) {
        return money(jdbc.queryForObject("""
                SELECT (SELECT COALESCE(SUM(amount),0) FROM yshop_store_guest_cash_ledger
                        WHERE shop_id=? AND event_type='REFUND' AND method='bank_transfer' AND currency='VND' AND occurred_at>=? AND occurred_at<?)
                     + (SELECT COALESCE(SUM(r.returned_amount),0)
                """ + EVENTS + """
                         WHERE e.shop_id=? AND r.return_method='bank_transfer' AND r.reviewed_at>=? AND r.reviewed_at<?)
                """, BigDecimal.class, shopId, from, to, shopId, from, to));
    }

    private PageResult<ReviewRow> rows(String where, PageParam page, List<Object> filters) {
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + EVENTS + where, Long.class, filters.toArray());
        var parameters = new ArrayList<>(filters);
        parameters.add(page.getPageSize());
        parameters.add((page.getPageNo() - 1L) * page.getPageSize());
        var rows = jdbc.query("""
                SELECT e.id, e.provider, e.order_id, e.order_code, e.reference, e.amount, e.currency, e.outcome, e.reason, e.received_at,
                       IF(e.provider='PAYOS', (SELECT amount FROM yshop_store_payos_link WHERE order_code=e.order_code),
                          (SELECT amount FROM yshop_store_guest_vietqr_intent WHERE order_id=e.order_id)) AS expected_amount,
                       o.number_id AS order_number,
                       IF(o.paid=0 AND o.status>=0 AND o.refund_status=0, o.pay_price-COALESCE(o.collected_price,0), NULL) AS due,
                       (SELECT %s) AS recorded,
                       r.action, r.reason AS review_reason, r.reviewed_at, r.applied_amount, r.returned_amount, r.return_method,
                       target.number_id AS target_number, u.nickname
                """.formatted(RECORDED_BY_HAND.formatted("e.order_id", "e.shop_id", "e.amount")) + EVENTS + """
                LEFT JOIN yshop_store_order o ON o.id=e.order_id
                LEFT JOIN yshop_store_order target ON target.id=r.order_id
                LEFT JOIN system_users u ON u.id=r.actor_id
                """ + where + " ORDER BY e.id DESC LIMIT ? OFFSET ?", (rs, index) -> {
            BigDecimal amount = rs.getBigDecimal("amount");
            BigDecimal expected = rs.getBigDecimal("expected_amount");
            String reason = rs.getString("reason");
            if ("AMOUNT_MISMATCH".equals(reason) && expected != null) {
                int difference = amount.compareTo(expected);
                if (difference < 0) reason = "AMOUNT_SHORT";
                if (difference > 0) reason = "AMOUNT_OVER";
            }
            LocalDateTime reviewedAt = rs.getObject("reviewed_at", LocalDateTime.class);
            boolean real = "PAYOS".equals(rs.getString("provider")) && "VND".equals(rs.getString("currency"));
            return new ReviewRow(rs.getLong("id"), rs.getObject("order_id", Long.class),
                    rs.getObject("order_number", Long.class), rs.getString("order_code"), rs.getString("reference"),
                    money(amount), money(expected), rs.getString("currency"),
                    rs.getString("outcome"), reason, rs.getObject("received_at", LocalDateTime.class), reviewedAt != null,
                    rs.getString("review_reason"), reviewedAt, real, money(rs.getBigDecimal("due")),
                    real ? money(rs.getBigDecimal("recorded")) : null, reviewedAt == null ? null : new Handled(rs.getString("action"),
                    rs.getObject("target_number", Long.class), money(rs.getBigDecimal("applied_amount")),
                    money(rs.getBigDecimal("returned_amount")), rs.getString("return_method"), rs.getString("nickname")));
        }, parameters.toArray());
        return new PageResult<>(rows, total);
    }

    /**
     * Xử lý một khoản. {@code decision} mang các số nhân viên đang thấy: người khác vừa thu thêm thì từ chối thay vì ghi số khác.
     * Gửi lại cùng quyết định trả kết quả cũ.
     */
    // READ_COMMITTED: các lần đọc sau khóa phải thấy khoản người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Resolution review(Long eventId, Long requestedShop, Decision decision) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        String note = decision.note() == null ? "" : decision.note().strip();
        if (note.length() > 200 || note.codePoints().anyMatch(Character::isISOControl)
                || note.isEmpty() && decision.action() == Action.NOTE) {
            throw exception(REASON_REQUIRED);
        }
        boolean needsOrder = decision.action() == Action.APPLY || decision.action() == Action.RECORDED;
        if (needsOrder != (decision.orderId() != null)) {
            throw exception(INCOMPLETE);
        }
        // Khóa đơn trước, cùng thứ tự với thu tiền, hủy đơn và ghi giao dịch mới của payOS.
        var order = needsOrder ? cash.lock(decision.orderId(), shopId, GuestOrderScope.DESK) : null;
        var event = jdbc.query("""
                SELECT provider, reference, amount, currency FROM yshop_store_guest_vietqr_event
                WHERE id=? AND shop_id=? AND outcome='REVIEW'
                FOR UPDATE
                """, (rs, row) -> new Event(rs.getString("provider"), rs.getString("reference"), rs.getBigDecimal("amount"),
                rs.getString("currency")), eventId, shopId).stream().findFirst().orElseThrow(() -> exception(NOT_FOUND));
        var previous = previous(eventId);
        // Ghi chú chỉ là tạm, ví dụ "đang hỏi khách", nên vẫn xử lý tiếp được.
        boolean noted = previous != null && previous.action() == Action.NOTE && decision.action() != Action.NOTE;
        if (previous != null && !noted) {
            // Người khác xử lý trước thì không coi là gửi lại, vì cả hai có thể vừa trả tiền cho khách.
            if (!actorId.equals(previous.actorId())) {
                throw exception(REVIEWED_BY_OTHER, actorName(previous.actorId()));
            }
            if (!previous.same(decision, note)) {
                throw exception(ALREADY_REVIEWED);
            }
            return resolution(eventId, previous);
        }
        if (noted) {
            String both = previous.note() + (note.isEmpty() ? "" : " · " + note);
            note = both.length() <= 200 ? both : note;
        }
        if (decision.action() != Action.NOTE && !("PAYOS".equals(event.provider()) && "VND".equals(event.currency()))) {
            throw exception(NOTE_ONLY);
        }

        var now = LocalDateTime.now().withNano(0);
        var saved = switch (decision.action()) {
            case NOTE -> new Saved(actorId, Action.NOTE, null, BigDecimal.ZERO, BigDecimal.ZERO, null, false, null, note, now);
            case RETURNED -> {
                requireReturn(decision, event.amount());
                boolean outside = payOut(shopId, actorId, eventId, event, decision.returnMethod(), event.amount());
                yield new Saved(actorId, Action.RETURNED, null, BigDecimal.ZERO, event.amount(), decision.returnMethod(), outside, null, note, now);
            }
            case RECORDED -> {
                var recorded = recordedByHand(requireOrder(order), shopId, event.amount());
                var claimed = event.amount().min(recorded.free());
                var part = split(shopId, actorId, eventId, event, decision, claimed, recorded.free());
                yield new Saved(actorId, Action.RECORDED, order.id(), claimed, part.excess(), part.method(), part.outside(),
                        recorded.ledgerId(), note, now);
            }
            case APPLY -> apply(requireOrder(order), shopId, actorId, eventId, event, decision, note, now);
        };
        String columns = "actor_id=?, reason=?, reviewed_at=?, action=?, order_id=?, applied_amount=?, returned_amount=?,"
                + " return_method=?, outside_shift=?, ledger_id=?";
        jdbc.update(noted ? "UPDATE yshop_store_guest_vietqr_review SET " + columns + " WHERE event_id=?"
                : "INSERT INTO yshop_store_guest_vietqr_review SET " + columns + ", event_id=?",
                actorId, note, now, saved.action().name(), saved.orderId(), saved.applied(), saved.returned(),
                saved.returnMethod(), saved.outsideShift(), saved.ledgerId(), eventId);
        return resolution(eventId, saved);
    }

    /** Ghi vào đơn tối đa số còn phải thu. Phần dư phải trả lại khách ngay trong cùng quyết định này. */
    private Saved apply(DueOrder order, Long shopId, Long actorId, Long eventId, Event event, Decision decision, String note,
                        LocalDateTime now) {
        if (order.paid() || order.closed()) {
            throw exception(ORDER_CLOSED);
        }
        var applied = event.amount().min(order.due());
        if (applied.signum() <= 0) {
            throw exception(ORDER_CLOSED);
        }
        // Trả tiền mặt cần khóa ghi của ca, nên làm trước khi khoản thu giữ khóa đọc của cùng ca đó.
        var part = split(shopId, actorId, eventId, event, decision, applied, order.due());
        Long ledgerId = cash.captureReceived(order, shopId, actorId, applied, now);
        return new Saved(actorId, Action.APPLY, order.id(), applied, part.excess(), part.method(), part.outside(), ledgerId, note, now);
    }

    /** Kiểm số nhân viên đang thấy, và ghi việc trả lại phần dư nếu có. {@code limit} chỉ để báo lỗi. */
    private Excess split(Long shopId, Long actorId, Long eventId, Event event, Decision decision, BigDecimal applied, BigDecimal limit) {
        if (decision.applied() == null || decision.applied().compareTo(applied) != 0) {
            throw exception(AMOUNT_CHANGED, money(limit));
        }
        var excess = event.amount().subtract(applied);
        if (excess.signum() == 0) {
            if (decision.returnMethod() != null || decision.returned() != null && decision.returned().signum() != 0) {
                throw exception(INCOMPLETE);
            }
            return new Excess(excess, null, false);
        }
        requireReturn(decision, excess);
        return new Excess(excess, decision.returnMethod(), payOut(shopId, actorId, eventId, event, decision.returnMethod(), excess));
    }

    private static void requireReturn(Decision decision, BigDecimal amount) {
        if (decision.returnMethod() == null || decision.returned() == null || decision.returned().compareTo(amount) != 0) {
            throw exception(INCOMPLETE);
        }
    }

    private static DueOrder requireOrder(DueOrder order) {
        if (order == null) {
            throw exception(ORDER_NOT_FOUND);
        }
        return order;
    }

    /**
     * Trả bằng tiền mặt thì trừ két của ca đang mở. Trả bằng chuyển khoản không đụng tới két.
     * Trả về true khi trả tiền mặt mà chưa mở ca, nên không két nào bị trừ.
     */
    private boolean payOut(Long shopId, Long actorId, Long eventId, Event event, String method, BigDecimal amount) {
        return PayTypeEnum.CASH.getValue().equals(method) && !shifts.payOut(shopId, actorId, amount,
                "Trả lại khách tiền VietQR " + event.reference(), DigestUtil.sha256Hex("vietqr-review:" + eventId));
    }

    private Recorded recordedByHand(DueOrder order, Long shopId, BigDecimal amount) {
        String value = amount.toBigIntegerExact().toString();
        return jdbc.query("SELECT l.id, " + RECORDED_BY_HAND.formatted("?", "?", value), (rs, row) -> new Recorded(rs.getLong("id"),
                rs.getBigDecimal("free")), order.id(), shopId).stream().findFirst().orElseThrow(() -> exception(NOT_RECORDED));
    }

    private String actorName(Long actorId) {
        return jdbc.queryForList("SELECT nickname FROM system_users WHERE id=?", String.class, actorId).stream()
                .filter(Objects::nonNull).findFirst().orElse("Nhân viên khác");
    }

    private Saved previous(Long eventId) {
        return jdbc.query("""
                SELECT actor_id, action, order_id, applied_amount, returned_amount, return_method, outside_shift, ledger_id, reason, reviewed_at
                FROM yshop_store_guest_vietqr_review WHERE event_id=?
                """, (rs, row) -> new Saved(rs.getLong("actor_id"), Action.valueOf(rs.getString("action")), rs.getObject("order_id", Long.class),
                rs.getBigDecimal("applied_amount"), rs.getBigDecimal("returned_amount"), rs.getString("return_method"),
                rs.getBoolean("outside_shift"), rs.getObject("ledger_id", Long.class), rs.getString("reason"),
                rs.getObject("reviewed_at", LocalDateTime.class)), eventId).stream().findFirst().orElse(null);
    }

    private Resolution resolution(Long eventId, Saved saved) {
        return new Resolution(eventId, true, saved.note(), saved.reviewedAt(), saved.action().name(), money(saved.applied()),
                money(saved.returned()), saved.returnMethod(), saved.outsideShift());
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.toBigIntegerExact().toString();
    }

    public enum Action { NOTE, APPLY, RECORDED, RETURNED }

    /**
     * {@code applied} và {@code returned} là số nhân viên đang thấy. {@code returnMethod} là cash hoặc bank_transfer, nghĩa là
     * nhân viên xác nhận đã trả tiền cho khách bằng cách đó.
     */
    public record Decision(Action action, Long orderId, BigDecimal applied, BigDecimal returned, String returnMethod, String note) {}

    private record Event(String provider, String reference, BigDecimal amount, String currency) {}

    private record Recorded(Long ledgerId, BigDecimal free) {}

    private record Excess(BigDecimal excess, String method, boolean outside) {}

    private record Saved(Long actorId, Action action, Long orderId, BigDecimal applied, BigDecimal returned, String returnMethod,
                         boolean outsideShift, Long ledgerId, String note, LocalDateTime reviewedAt) {
        boolean same(Decision decision, String text) {
            return action == decision.action() && Objects.equals(orderId, decision.orderId())
                    && (action != Action.NOTE || note.equals(text))
                    && Objects.equals(returnMethod, decision.returnMethod())
                    && (orderId == null || decision.applied() != null && applied.compareTo(decision.applied()) == 0);
        }
    }

    public record Status(String mode, long pending) {}

    /**
     * {@code orderNumber} là số gọi món, trống khi không tra ra đơn. {@code resolvable} là khoản tiền thật nên xử lý được vào sổ.
     * {@code due} là số đơn đó còn phải thu, trống khi đơn đã thu hoặc đã hủy. {@code recordedByHand} là số tiền chuyển khoản
     * thu ngân đã ghi tay cho đơn mà chưa nối với giao dịch nào, trống khi không có.
     */
    public record ReviewRow(Long id, Long orderId, Long orderNumber, String orderCode, String reference, String amount,
                            String expectedAmount, String currency, String outcome, String reason, LocalDateTime receivedAt,
                            boolean reviewed, String reviewReason, LocalDateTime reviewedAt, boolean resolvable, String due,
                            String recordedByHand, Handled handled) {}

    public record Payable(Long id, Long orderNumber, String place, LocalDateTime createdAt, String due) {}

    public record Handled(String action, Long orderNumber, String applied, String returned, String returnMethod, String actor) {}

    /** {@code outsideShift} là đã trả tiền mặt khi chưa mở ca, nên không trừ vào két của ca nào. */
    public record Resolution(Long id, boolean reviewed, String reviewReason, LocalDateTime reviewedAt, String action,
                             String applied, String returned, String returnMethod, boolean outsideShift) {}

    /** {@code received} bằng tổng của matched, applied, returned, noted và pending. */
    public record Summary(long entries, String received, String matched, String applied, String returned, String noted,
                          String pending, String sentOut) {}

    public record Day(Summary summary, PageResult<ReviewRow> transactions) {}
}
