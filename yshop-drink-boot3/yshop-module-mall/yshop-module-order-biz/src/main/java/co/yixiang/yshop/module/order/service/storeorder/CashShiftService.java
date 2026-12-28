package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/** Mở ca, ghi thu chi ngoài đơn hàng và chốt két. Mỗi chi nhánh có tối đa một ca đang mở. */
@Service
@RequiredArgsConstructor
public class CashShiftService {
    private static final ErrorCode ALREADY_OPEN = new ErrorCode(409, "Chi nhánh đang có một ca mở. Tải lại để xem ca đó.");
    private static final ErrorCode NOT_FOUND = new ErrorCode(404, "Không tìm thấy ca.");
    private static final ErrorCode CLOSED = new ErrorCode(409, "Ca này đã đóng. Tải lại để xem số liệu.");
    private static final ErrorCode NOT_ENOUGH = new ErrorCode(409, "Số tiền chi lớn hơn tiền trong két của ca.");
    private static final ErrorCode REASON_REQUIRED = new ErrorCode(400, "Vui lòng nhập lý do.");
    private static final ErrorCode REQUEST_CHANGED = new ErrorCode(409, "Mã yêu cầu đã được dùng cho một khoản khác.");
    private static final ErrorCode STALE = new ErrorCode(409, "Tiền trong ca vừa thay đổi. Tải lại số liệu rồi đếm và chốt lại.");
    private static final ErrorCode DIFFERENCE_NOTE = new ErrorCode(400, "Tiền đếm lệch với sổ. Vui lòng ghi lý do chênh lệch.");
    private static final String SHIFTS = """
            SELECT s.id, s.shop_id, s.open_marker, s.opened_at, s.opening_cash, s.closed_at, s.expected_cash, s.counted_cash,
                   s.note, opener.nickname AS opened_by, closer.nickname AS closed_by
            FROM yshop_store_cash_shift s
            LEFT JOIN system_users opener ON opener.id=s.opened_by
            LEFT JOIN system_users closer ON closer.id=s.closed_by
            """;

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final GuestDeskCash cash;
    private final PayosChannels payos;

    @Transactional(readOnly = true)
    public Current current(Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        var shift = reports(SHIFTS + " WHERE s.shop_id=? AND s.open_marker=1", shopId).stream().findFirst().orElse(null);
        var last = jdbc.query("""
                SELECT counted_cash, closed_at FROM yshop_store_cash_shift
                WHERE shop_id=? AND closed_at IS NOT NULL ORDER BY closed_at DESC, id DESC LIMIT 1
                """, (rs, row) -> new LastClose(money(rs.getBigDecimal("counted_cash")),
                rs.getObject("closed_at", LocalDateTime.class)), shopId).stream().findFirst().orElse(null);
        // Khoản ghi hôm nay mà không thuộc ca nào. Không cộng vào ca, để chủ quán tự quyết định cách xử lý.
        var outside = jdbc.queryForObject("""
                SELECT COUNT(*) AS entries, COALESCE(SUM(net),0) AS net FROM (
                    SELECT IF(event_type='CAPTURE', CAST(amount AS SIGNED), -CAST(amount AS SIGNED)) AS net FROM yshop_store_guest_cash_ledger
                    WHERE shop_id=? AND shift_id IS NULL AND method='cash' AND currency='VND' AND occurred_at>=?
                    UNION ALL
                    SELECT -CAST(r.returned_amount AS SIGNED) FROM yshop_store_guest_vietqr_review r
                    JOIN yshop_store_guest_vietqr_event e ON e.id=r.event_id
                    WHERE e.shop_id=? AND r.outside_shift=1 AND r.reviewed_at>=?) entries
                """, (rs, row) -> new Outside(rs.getLong("entries"), money(rs.getBigDecimal("net"))),
                shopId, LocalDate.now().atStartOfDay(), shopId, LocalDate.now().atStartOfDay());
        var waiting = jdbc.queryForObject("""
                SELECT COUNT(CASE WHEN paid=0 AND status>=0 THEN 1 END) AS unpaid,
                       COUNT(CASE WHEN status=-2 AND refund_status=1 AND pay_type IN ('cash','bank_transfer','mixed') THEN 1 END) AS refunds
                FROM yshop_store_order
                WHERE shop_id=? AND uid=0 AND currency='VND' AND %s AND COALESCE(is_system_del,0)=0
                """.formatted(GuestOrderScope.DESK), (rs, row) -> new long[]{rs.getLong("unpaid"), rs.getLong("refunds")}, shopId);
        // Tiền payOS báo muộn, sau khi đóng ca, cũng nằm ở đây. Ca đã đóng giữ nguyên số.
        var outsideTransfers = jdbc.queryForObject("""
                SELECT COUNT(*) AS entries, COALESCE(SUM(IF(event_type='CAPTURE', amount, -amount)),0) AS net
                FROM yshop_store_guest_cash_ledger
                WHERE shop_id=? AND shift_id IS NULL AND method='bank_transfer' AND currency='VND' AND occurred_at>=?
                """, (rs, row) -> new Outside(rs.getLong("entries"), money(rs.getBigDecimal("net"))),
                shopId, LocalDate.now().atStartOfDay());
        long openCodes = jdbc.queryForObject("""
                SELECT COUNT(DISTINCT l.order_id) FROM yshop_store_payos_link l JOIN yshop_store_order o ON o.id=l.order_id
                WHERE l.shop_id=? AND l.status='PENDING' AND l.expires_at>? AND o.paid=0 AND o.status>=0
                """, Long.class, shopId, now());
        long pending = GuestVietQrReview.pending(jdbc, payos, shopId);
        return new Current(shift, last, outside, waiting[0], waiting[1], outsideTransfers, openCodes, pending);
    }

    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót khoản người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Report open(Long requestedShop, String openingCash) {
        Long shopId = guestOrders.requireShop(requestedShop);
        try {
            jdbc.update("INSERT INTO yshop_store_cash_shift (shop_id, opened_by, opened_at, opening_cash) VALUES (?, ?, ?, ?)",
                    shopId, actor(), now(), new BigDecimal(openingCash));
        } catch (DuplicateKeyException alreadyOpen) {
            throw exception(ALREADY_OPEN);
        }
        return reports(SHIFTS + " WHERE s.shop_id=? AND s.open_marker=1", shopId).get(0);
    }

    /** Thu hoặc chi tiền mặt không thuộc đơn hàng. Gửi lại cùng {@code requestId} không ghi thêm. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Report move(Long shiftId, Long requestedShop, Direction direction, String amount, String reason, String requestId) {
        Long actorId = actor();
        var shift = lock(shiftId, requestedShop);
        String text = text(reason);
        if (text == null) {
            throw exception(REASON_REQUIRED);
        }
        String key = DigestUtil.sha256Hex(requestId);
        var value = new BigDecimal(amount);
        var saved = jdbc.query("""
                SELECT direction, amount, reason FROM yshop_store_cash_movement WHERE shift_id=? AND request_key=?
                """, (rs, row) -> direction.name().equals(rs.getString("direction"))
                && value.compareTo(rs.getBigDecimal("amount")) == 0 && text.equals(rs.getString("reason")), shiftId, key);
        if (!saved.isEmpty()) {
            if (!saved.get(0)) {
                throw exception(REQUEST_CHANGED);
            }
            return report(shiftId);
        }
        if (!shift.open()) {
            throw exception(CLOSED);
        }
        if (direction == Direction.OUT && value.compareTo(new BigDecimal(report(shiftId).expectedCash())) > 0) {
            throw exception(NOT_ENOUGH);
        }
        jdbc.update("""
                INSERT INTO yshop_store_cash_movement (shift_id, actor_id, direction, amount, reason, request_key, occurred_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, shiftId, actorId, direction.name(), value, text, key, now());
        return report(shiftId);
    }

    /** Tiền mặt trả khách ngoài đơn hàng, trong giao dịch của nơi gọi. Trả về false khi chưa mở ca nên không có két để trừ. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean payOut(Long shopId, Long actorId, BigDecimal amount, String reason, String key) {
        var open = jdbc.queryForList("SELECT id FROM yshop_store_cash_shift WHERE shop_id=? AND open_marker=1 FOR UPDATE",
                Long.class, shopId);
        if (open.isEmpty()) {
            return false;
        }
        Long shiftId = open.get(0);
        if (amount.compareTo(new BigDecimal(report(shiftId).expectedCash())) > 0) {
            throw exception(NOT_ENOUGH);
        }
        jdbc.update("""
                INSERT INTO yshop_store_cash_movement (shift_id, actor_id, direction, amount, reason, request_key, occurred_at)
                VALUES (?, ?, 'OUT', ?, ?, ?, ?)
                """, shiftId, actorId, amount, reason, key, now());
        return true;
    }

    /**
     * Chốt ca với số tiền đếm được. {@code expectedCash} là số nhân viên đang thấy: nếu vừa có thêm khoản thu thì từ chối,
     * để không ai chốt trên số liệu cũ.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Report close(Long shiftId, Long requestedShop, String countedCash, String expectedCash, String note) {
        Long actorId = actor();
        var shift = lock(shiftId, requestedShop);
        String text = text(note);
        var counted = new BigDecimal(countedCash);
        var current = report(shiftId);
        if (!shift.open()) {
            // Gửi lại sau khi mất phản hồi.
            if (countedCash.equals(current.countedCash()) && actorId.equals(shift.closedBy())) {
                return current;
            }
            throw exception(CLOSED);
        }
        if (!current.expectedCash().equals(expectedCash)) {
            throw exception(STALE);
        }
        if (text == null && counted.compareTo(new BigDecimal(expectedCash)) != 0) {
            throw exception(DIFFERENCE_NOTE);
        }
        jdbc.update("""
                UPDATE yshop_store_cash_shift
                SET open_marker=NULL, closed_by=?, closed_at=?, expected_cash=?, counted_cash=?, note=?
                WHERE id=? AND open_marker=1
                """, actorId, now(), new BigDecimal(expectedCash), counted, text, shiftId);
        return report(shiftId);
    }

    @Transactional(readOnly = true)
    public PageResult<Report> history(Long requestedShop, PageParam page) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM yshop_store_cash_shift WHERE shop_id=? AND closed_at IS NOT NULL",
                Long.class, shopId);
        return new PageResult<>(reports(SHIFTS + " WHERE s.shop_id=? AND s.closed_at IS NOT NULL ORDER BY s.closed_at DESC, s.id DESC"
                + " LIMIT ? OFFSET ?", shopId, page.getPageSize(), (page.getPageNo() - 1L) * page.getPageSize()), total);
    }

    // Khóa qua (shop_id, open_marker), đúng mục chỉ mục mà OpenShift giữ khi ghi khoản thu. Khóa theo id sẽ không chặn
    // được nhau, vì câu đọc của OpenShift chỉ chạm tới chỉ mục. Sau khi giữ khóa, không khoản nào của ca còn ghi dở.
    private Locked lock(Long shiftId, Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        var open = jdbc.queryForList("SELECT id FROM yshop_store_cash_shift WHERE shop_id=? AND open_marker=1 FOR UPDATE",
                Long.class, shopId);
        if (open.contains(shiftId)) {
            return new Locked(true, null);
        }
        return jdbc.query("SELECT closed_by FROM yshop_store_cash_shift WHERE id=? AND shop_id=?",
                (rs, row) -> new Locked(false, rs.getObject("closed_by", Long.class)), shiftId, shopId)
                .stream().findFirst().orElseThrow(() -> exception(NOT_FOUND));
    }

    private Report report(Long shiftId) {
        return reports(SHIFTS + " WHERE s.id=?", shiftId).get(0);
    }

    private List<Report> reports(String sql, Object... parameters) {
        var rows = jdbc.query(sql, (rs, row) -> new Row(rs.getLong("id"), rs.getLong("shop_id"), rs.getObject("open_marker") != null,
                rs.getObject("opened_at", LocalDateTime.class), rs.getString("opened_by"), rs.getBigDecimal("opening_cash"),
                rs.getObject("closed_at", LocalDateTime.class), rs.getString("closed_by"), rs.getBigDecimal("expected_cash"),
                rs.getBigDecimal("counted_cash"), rs.getString("note")), parameters);
        return rows.stream().map(this::report).toList();
    }

    private Report report(Row shift) {
        var movements = jdbc.query("""
                SELECT m.direction, m.amount, m.reason, m.occurred_at, u.nickname
                FROM yshop_store_cash_movement m LEFT JOIN system_users u ON u.id=m.actor_id
                WHERE m.shift_id=? ORDER BY m.id
                """, (rs, row) -> new Movement(Direction.valueOf(rs.getString("direction")), money(rs.getBigDecimal("amount")),
                rs.getString("reason"), rs.getString("nickname"), rs.getObject("occurred_at", LocalDateTime.class)), shift.id());
        var in = sum(movements, Direction.IN);
        var out = sum(movements, Direction.OUT);
        var totals = cash.shiftTotals(shift.id(), shift.shopId(), shift.openedAt(), shift.open() ? now() : shift.closedAt());
        // Ca đã đóng giữ đúng số lúc chốt.
        var expected = shift.open() ? shift.openingCash().add(new BigDecimal(totals.net())).add(in).subtract(out) : shift.expectedCash();
        return new Report(shift.id(), shift.shopId(), shift.open() ? "OPEN" : "CLOSED", shift.openedAt(), shift.openedBy(),
                money(shift.openingCash()), totals, money(in), money(out), movements, money(expected),
                money(shift.countedCash()), shift.open() ? null : money(shift.countedCash().subtract(expected)),
                shift.note(), shift.closedAt(), shift.closedBy());
    }

    private static BigDecimal sum(List<Movement> movements, Direction direction) {
        return movements.stream().filter(movement -> movement.direction() == direction)
                .map(movement -> new BigDecimal(movement.amount())).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static Long actor() {
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        return actorId;
    }

    private static LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.toBigIntegerExact().toString();
    }

    public enum Direction { IN, OUT }

    private record Locked(boolean open, Long closedBy) {}

    private record Row(Long id, Long shopId, boolean open, LocalDateTime openedAt, String openedBy, BigDecimal openingCash,
                       LocalDateTime closedAt, String closedBy, BigDecimal expectedCash, BigDecimal countedCash, String note) {}

    /** {@code totals} gồm tiền mặt ở cấp ngoài và chuyển khoản tách riêng. {@code expectedCash} chỉ là tiền trong két. */
    public record Report(Long id, Long shopId, String status, LocalDateTime openedAt, String openedBy, String openingCash,
                         GuestDeskCash.Shift totals, String otherIn, String otherOut, List<Movement> movements,
                         String expectedCash, String countedCash, String difference, String note,
                         LocalDateTime closedAt, String closedBy) {}

    public record Movement(Direction direction, String amount, String reason, String actor, LocalDateTime occurredAt) {}

    /**
     * {@code openCodes} là số đơn khách đang mở mã VietQR, tiền có thể tới sau khi đóng ca.
     * {@code pendingTransfers} là số khoản VietQR chưa xử lý.
     */
    public record Current(Report shift, LastClose lastClose, Outside outside, long unpaidOrders, long awaitingRefunds,
                          Outside outsideTransfers, long openCodes, long pendingTransfers) {}

    public record LastClose(String countedCash, LocalDateTime closedAt) {}

    /** Các khoản ghi hôm nay khi không có ca mở. */
    public record Outside(long entries, String net) {}
}
