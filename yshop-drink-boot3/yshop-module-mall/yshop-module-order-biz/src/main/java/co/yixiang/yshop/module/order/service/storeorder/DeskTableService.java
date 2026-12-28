package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.DeskTableQuery.HoldingOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/**
 * Chuyển, gộp, dọn bàn và thu chung. Mọi thao tác khóa bàn trước rồi mới tới đơn, cùng thứ tự với đơn QR và đơn quầy,
 * nên danh sách đơn của bàn không đổi trong lúc xử lý.
 */
@Service
@RequiredArgsConstructor
public class DeskTableService {
    private static final ErrorCode SAME_TABLE = new ErrorCode(400, "Vui lòng chọn một bàn khác.");
    private static final ErrorCode NOT_SELECTED = new ErrorCode(400, "Đơn cần chuyển không nằm trong danh sách đơn của bàn.");
    private static final ErrorCode TARGET_DISABLED = new ErrorCode(409, "Bàn chuyển tới đã ngừng sử dụng.");
    private static final ErrorCode MERGE_REQUIRED = new ErrorCode(409, "Bàn {} đang có khách. Xác nhận gộp bàn để tiếp tục.");
    private static final ErrorCode STALE = new ErrorCode(409, "Đơn của bàn vừa thay đổi. Vui lòng tải lại bàn.");
    private static final ErrorCode REQUEST_CHANGED = new ErrorCode(409, "Mã yêu cầu đã được dùng cho một thao tác khác.");
    private static final ErrorCode NOT_SERVED = new ErrorCode(409, "Bàn còn món chưa giao nên chưa dọn được.");
    private static final ErrorCode NOT_PAID = new ErrorCode(409, "Bàn còn tiền chưa thu nên chưa dọn được.");
    private static final ErrorCode TOTAL_CHANGED = new ErrorCode(409, "Tổng tiền phải khớp số tiền của các đơn. Vui lòng tải lại bàn.");
    private static final ErrorCode TENDERED_SHORT = new ErrorCode(400, "Số tiền khách đưa chưa đủ.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final DeskTableQuery tables;
    private final GuestDeskCash cash;

    /**
     * Chuyển các đơn được chọn, hoặc mọi đơn đang giữ bàn khi {@code selected} trống. {@code seen} là danh sách đơn nhân viên
     * đang thấy: khách vừa đặt thêm hoặc người khác vừa chuyển thì từ chối. Bàn gốc của đơn giữ nguyên.
     */
    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót thao tác người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Moved move(Long requestedShop, Long fromId, Long toId, List<Long> seen, List<Long> selected, boolean merge,
                      String requestId) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = actor();
        if (fromId.equals(toId)) {
            throw exception(SAME_TABLE);
        }
        var expected = sorted(seen);
        var moving = selected == null || selected.isEmpty() ? expected : sorted(selected);
        if (!new HashSet<>(expected).containsAll(moving)) {
            throw exception(NOT_SELECTED);
        }
        String key = DigestUtil.sha256Hex(requestId);
        String hash = hash(fromId, toId, expected, moving, merge);

        // Khóa bàn có mã nhỏ trước, để hai lượt chuyển ngược chiều không khóa chéo.
        var first = lockTable(shopId, Math.min(fromId, toId));
        var second = lockTable(shopId, Math.max(fromId, toId));
        var from = first.id().equals(fromId) ? first : second;
        var to = from == first ? second : first;
        var saved = moved(shopId, key, hash);
        if (saved != null) {
            return saved;
        }
        if (!to.enabled()) {
            throw exception(TARGET_DISABLED);
        }
        // Khóa đơn rồi mới so, để đơn vừa bị hủy hoặc vừa xong không lọt vào lượt chuyển.
        lockOrders(shopId, expected);
        if (!ids(tables.holding(shopId, fromId)).equals(expected)) {
            throw exception(STALE);
        }
        boolean occupied = !tables.holding(shopId, toId).isEmpty();
        if (occupied && !merge) {
            throw exception(MERGE_REQUIRED, to.label());
        }

        var now = now();
        jdbc.batchUpdate("""
                INSERT INTO yshop_store_table_move_log
                    (shop_id, order_id, actor_id, kind, from_table_id, from_table_label, to_table_id, to_table_label,
                     request_key, request_hash, moved_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, moving.stream().map(id -> new Object[]{shopId, id, actorId, occupied ? "MERGE" : "MOVE",
                from.id(), from.label(), to.id(), to.label(), key, hash, now}).toList());
        // Về lại bàn gốc thì để trống bàn đang phục vụ. Mã lượt chuyển vẫn giữ để biết đơn tới bàn trước hay sau lần dọn cuối.
        jdbc.update("""
                UPDATE yshop_store_order o
                JOIN yshop_store_table_move_log l ON l.shop_id=? AND l.request_key=? AND l.order_id=o.id
                SET o.serving_table_id=IF(l.to_table_id=o.guest_table_id, NULL, l.to_table_id),
                    o.serving_table_label=IF(l.to_table_id=o.guest_table_id, NULL, l.to_table_label),
                    o.serving_move_id=l.id, o.update_time=?
                """, shopId, key, now);
        return moved(shopId, key, hash);
    }

    /** Khách đã đi và bàn đã dọn. Bấm lại khi bàn đã trống không có tác dụng gì thêm. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void clear(Long requestedShop, Long tableId, List<Long> seen) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = actor();
        lockTable(shopId, tableId);
        var orders = tables.holding(shopId, tableId);
        if (orders.isEmpty()) {
            return;
        }
        if (orders.stream().anyMatch(HoldingOrder::unserved)) {
            throw exception(NOT_SERVED);
        }
        if (orders.stream().anyMatch(HoldingOrder::unpaid)) {
            throw exception(NOT_PAID);
        }
        if (!ids(orders).equals(sorted(seen))) {
            throw exception(STALE);
        }
        jdbc.update("""
                UPDATE yshop_store_table
                SET cleared_order_id=GREATEST(COALESCE(cleared_order_id,0), ?),
                    cleared_move_id=GREATEST(COALESCE(cleared_move_id,0), ?), cleared_by=?, cleared_at=?
                WHERE id=?
                """, last(orders.stream().filter(order -> order.moveId() == null).map(HoldingOrder::id)),
                last(orders.stream().map(HoldingOrder::moveId).filter(Objects::nonNull)), actorId, now(), tableId);
    }

    /**
     * Thu một lần cho nhiều đơn của bàn. Mỗi đơn vẫn có bút toán riêng trong sổ, nối với nhau bằng mã lần thu chung.
     * Chỉ cần một đơn không thu được thì cả giao dịch hủy.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Collected collect(Long requestedShop, Long tableId, List<Long> orderIds, String amount, String tendered,
                             PayTypeEnum method, String requestId) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = actor();
        var paying = sorted(orderIds);
        var total = new BigDecimal(amount);
        var handed = tendered == null || method != PayTypeEnum.CASH ? null : new BigDecimal(tendered);
        if (handed != null && handed.compareTo(total) < 0) {
            throw exception(TENDERED_SHORT);
        }
        String key = DigestUtil.sha256Hex(requestId);
        String hash = hash(tableId, paying, amount, handed == null ? "" : tendered, method.getValue());

        var table = lockTable(shopId, tableId);
        var saved = collected(shopId, key, hash);
        if (saved != null) {
            return saved;
        }
        // Khóa bàn giữ cho đơn không bị chuyển đi. Khóa đơn sau đó chặn lượt thu lẻ và lượt hủy cùng lúc.
        var orders = cash.lockUnpaid(shopId, paying);
        if (!new HashSet<>(ids(tables.holding(shopId, tableId))).containsAll(paying)) {
            throw exception(STALE);
        }
        if (orders.stream().map(GuestDeskCash.DueOrder::due).reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(total) != 0) {
            throw exception(TOTAL_CHANGED);
        }
        var now = now();
        try {
            jdbc.update("""
                    INSERT INTO yshop_store_table_payment
                        (shop_id, table_id, table_label, actor_id, method, amount, tendered, request_key, request_hash, paid_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, shopId, tableId, table.label(), actorId, method.getValue(), total, handed, key, hash, now);
        } catch (DuplicateKeyException usedAtAnotherTable) {
            throw exception(REQUEST_CHANGED);
        }
        Long paymentId = jdbc.queryForObject("SELECT id FROM yshop_store_table_payment WHERE shop_id=? AND request_key=?",
                Long.class, shopId, key);
        cash.captureGroup(paymentId, shopId, actorId, orders, method, now);
        return collected(shopId, key, hash);
    }

    private Table lockTable(Long shopId, Long tableId) {
        return jdbc.query("SELECT id, label, enabled FROM yshop_store_table WHERE id=? AND shop_id=? FOR UPDATE",
                (rs, row) -> new Table(rs.getLong("id"), rs.getString("label"), rs.getBoolean("enabled")), tableId, shopId)
                .stream().findFirst().orElseThrow(() -> exception(DeskTableQuery.TABLE_UNAVAILABLE));
    }

    // Đọc theo khóa chính để luôn khóa theo thứ tự mã đơn, như lúc thu chung.
    private void lockOrders(Long shopId, List<Long> orderIds) {
        var parameters = new ArrayList<Object>(List.of(shopId));
        parameters.addAll(orderIds);
        jdbc.queryForList("SELECT id FROM yshop_store_order FORCE INDEX (PRIMARY) WHERE shop_id=? AND id IN ("
                + String.join(",", Collections.nCopies(orderIds.size(), "?")) + ") ORDER BY id FOR UPDATE",
                Long.class, parameters.toArray());
    }

    private Moved moved(Long shopId, String key, String hash) {
        var orderIds = jdbc.queryForList("""
                SELECT order_id FROM yshop_store_table_move_log WHERE shop_id=? AND request_key=? ORDER BY order_id
                """, Long.class, shopId, key);
        return jdbc.query("""
                SELECT kind, from_table_id, from_table_label, to_table_id, to_table_label, moved_at, request_hash
                FROM yshop_store_table_move_log WHERE shop_id=? AND request_key=? ORDER BY id LIMIT 1
                """, (rs, row) -> {
            sameRequest(hash, rs.getString("request_hash"));
            return new Moved(rs.getString("kind"), rs.getLong("from_table_id"), rs.getString("from_table_label"),
                    rs.getLong("to_table_id"), rs.getString("to_table_label"), orderIds,
                    rs.getObject("moved_at", LocalDateTime.class));
        }, shopId, key).stream().findFirst().orElse(null);
    }

    private Collected collected(Long shopId, String key, String hash) {
        return jdbc.query("""
                SELECT id, table_id, table_label, method, amount, tendered, paid_at, request_hash
                FROM yshop_store_table_payment WHERE shop_id=? AND request_key=?
                """, (rs, row) -> {
            sameRequest(hash, rs.getString("request_hash"));
            var amount = rs.getBigDecimal("amount");
            var tendered = rs.getBigDecimal("tendered");
            return new Collected(rs.getLong("id"), rs.getLong("table_id"), rs.getString("table_label"),
                    rs.getString("method"), money(amount), money(tendered),
                    tendered == null ? null : money(tendered.subtract(amount)),
                    rs.getObject("paid_at", LocalDateTime.class), captures(rs.getLong("id")));
        }, shopId, key).stream().findFirst().orElse(null);
    }

    private List<Capture> captures(Long paymentId) {
        return jdbc.query("""
                SELECT order_id, amount FROM yshop_store_guest_cash_ledger
                WHERE table_payment_id=? AND event_type='CAPTURE' ORDER BY order_id
                """, (rs, row) -> new Capture(rs.getLong("order_id"), money(rs.getBigDecimal("amount"))), paymentId);
    }

    private static void sameRequest(String hash, String saved) {
        if (!hash.equals(saved)) {
            throw exception(REQUEST_CHANGED);
        }
    }

    private static String hash(Object... fields) {
        return DigestUtil.sha256Hex(JsonUtils.toJsonString(List.of(fields)));
    }

    private static List<Long> sorted(Collection<Long> ids) {
        return ids.stream().distinct().sorted().toList();
    }

    private static List<Long> ids(List<HoldingOrder> orders) {
        return orders.stream().map(HoldingOrder::id).toList();
    }

    private static long last(Stream<Long> ids) {
        return ids.max(Long::compare).orElse(0L);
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

    private static String money(BigDecimal value) {
        return value == null ? null : value.toBigIntegerExact().toString();
    }

    private record Table(Long id, String label, boolean enabled) {}

    /** {@code kind} là MOVE khi bàn chuyển tới đang trống, MERGE khi bàn đó đã có khách. */
    public record Moved(String kind, Long fromTableId, String fromLabel, Long toTableId, String toLabel,
                        List<Long> orderIds, LocalDateTime movedAt) {}

    /** {@code id} là mã lần thu chung, cũng nằm ở từng bút toán trong sổ quầy. */
    public record Collected(Long id, Long tableId, String tableLabel, String paymentMethod, String amount, String tendered,
                            String change, LocalDateTime paidAt, List<Capture> orders) {}

    public record Capture(Long orderId, String amount) {}
}
