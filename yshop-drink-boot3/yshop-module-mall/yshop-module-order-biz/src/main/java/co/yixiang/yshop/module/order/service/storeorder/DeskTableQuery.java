package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskOrderQuery.QueuedGuestOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/** Sơ đồ bàn. Trạng thái suy ra từ các đơn đang giữ bàn, không lưu riêng nên không lệch với đơn. */
@Service
@RequiredArgsConstructor
public class DeskTableQuery {
    static final ErrorCode TABLE_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy bàn.");
    /** Khách ngồi qua nửa đêm vẫn giữ bàn ít nhất chừng này giờ kể từ thao tác cuối. */
    private static final int KEEP_HOURS = 4;
    /** Đơn của ngày trước và đặt quá chừng này giờ là đơn tồn, không phải của khách đang ngồi. */
    private static final int OLD_HOURS = 6;
    /**
     * Đơn đang giữ bàn, bàn lấy theo nơi đang phục vụ. Đơn còn món chưa giao hoặc chưa thu tiền thì luôn giữ.
     * Đơn đã giao và đã thu giữ tới khi dọn bàn, hoặc tới {@link #forgottenBefore()} nếu nhân viên quên dọn.
     */
    // Ba nhánh lấy ứng viên theo chỉ mục. Gộp thành một điều kiện OR thì phải đọc toàn bộ lịch sử đơn mỗi lần tải sơ đồ.
    private static final String HOLDING = """
            FROM (SELECT id FROM yshop_store_order WHERE shop_id=? AND uid=0 AND status IN (0, 1, 2)
                  UNION SELECT id FROM yshop_store_order WHERE shop_id=? AND uid=0 AND paid=0 AND status=3
                  UNION SELECT id FROM yshop_store_order WHERE shop_id=? AND uid=0 AND update_time>=? AND status=3) held
            JOIN yshop_store_order o ON o.id=held.id
            JOIN yshop_store_table t ON t.id=COALESCE(o.serving_table_id, o.guest_table_id) AND t.shop_id=o.shop_id
            WHERE o.currency='VND' AND COALESCE(o.is_system_del,0)=0
              AND (o.status<3 OR o.paid=0 OR IF(o.serving_move_id IS NULL, o.id>COALESCE(t.cleared_order_id,0),
                                                                          o.serving_move_id>COALESCE(t.cleared_move_id,0)))
            """;

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;

    /** Bàn đang bật và bàn đã tắt nhưng còn khách. */
    @Transactional(readOnly = true)
    public List<Table> tables(Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        var orders = holding(shopId, null).stream().collect(Collectors.groupingBy(HoldingOrder::tableId));
        return jdbc.query("SELECT id, label, enabled FROM yshop_store_table WHERE shop_id=? ORDER BY label, id",
                (rs, row) -> table(rs.getLong("id"), rs.getString("label"), rs.getBoolean("enabled"),
                        orders.getOrDefault(rs.getLong("id"), List.of())), shopId)
                .stream().filter(table -> table.enabled() || table.orderCount() > 0).toList();
    }

    @Transactional(readOnly = true)
    public Detail detail(Long requestedShop, Long tableId) {
        Long shopId = guestOrders.requireShop(requestedShop);
        var held = holding(shopId, tableId);
        var table = jdbc.query("SELECT label, enabled FROM yshop_store_table WHERE id=? AND shop_id=?",
                (rs, row) -> table(tableId, rs.getString("label"), rs.getBoolean("enabled"), held), tableId, shopId)
                .stream().findFirst().orElseThrow(() -> exception(TABLE_UNAVAILABLE));
        var ids = held.stream().map(HoldingOrder::id).toList();
        return new Detail(table, guestOrders.withItems(shopId, ids), moves(ids),
                held.stream().filter(order -> order.unpaid() && order.old()).map(HoldingOrder::id).toList());
    }

    /** Các đơn đang giữ bàn, theo mã đơn. {@code tableId} trống thì lấy cả chi nhánh. Nơi gọi đã kiểm tra chi nhánh. */
    List<HoldingOrder> holding(Long shopId, Long tableId) {
        var parameters = new ArrayList<Object>(List.of(shopId, shopId, shopId, forgottenBefore()));
        String where = HOLDING;
        if (tableId != null) {
            where += " AND " + GuestOrderScope.AT_TABLE;
            parameters.add(tableId);
            parameters.add(tableId);
        }
        return jdbc.query("SELECT o.id, t.id AS table_id, o.status, o.paid, o.create_time, o.serving_move_id,"
                + " o.pay_price-COALESCE(o.collected_price,0) AS due "
                + where + " ORDER BY o.id", (rs, row) -> new HoldingOrder(rs.getLong("id"), rs.getLong("table_id"),
                rs.getInt("status") < 3, !rs.getBoolean("paid"), rs.getBigDecimal("due"),
                rs.getObject("create_time", LocalDateTime.class), rs.getObject("serving_move_id", Long.class)),
                parameters.toArray());
    }

    private static LocalDateTime forgottenBefore() {
        var today = LocalDate.now().atStartOfDay();
        var recent = LocalDateTime.now().minusHours(KEEP_HOURS);
        return recent.isBefore(today) ? recent : today;
    }

    private static boolean old(LocalDateTime createTime) {
        var now = LocalDateTime.now();
        return createTime.isBefore(LocalDate.now().atStartOfDay()) && createTime.isBefore(now.minusHours(OLD_HOURS));
    }

    private static String due(List<HoldingOrder> unpaid, boolean old) {
        return unpaid.stream().filter(order -> order.old() == old).map(HoldingOrder::due)
                .reduce(BigDecimal.ZERO, BigDecimal::add).toBigIntegerExact().toString();
    }

    private static Table table(Long id, String label, boolean enabled, List<HoldingOrder> orders) {
        long unserved = orders.stream().filter(HoldingOrder::unserved).count();
        var unpaid = orders.stream().filter(HoldingOrder::unpaid).toList();
        var state = orders.isEmpty() ? State.EMPTY : unserved > 0 ? State.SERVING
                : !unpaid.isEmpty() ? State.UNPAID : State.AWAITING_CLEAR;
        return new Table(id, label, enabled, state, orders.size(), unserved, unpaid.size(),
                due(unpaid, false), due(unpaid, true),
                orders.stream().map(HoldingOrder::createTime).min(LocalDateTime::compareTo).orElse(null));
    }

    private List<Move> moves(List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return List.of();
        }
        return jdbc.query("""
                SELECT l.order_id, l.kind, l.from_table_label, l.to_table_label, l.moved_at, u.nickname
                FROM yshop_store_table_move_log l LEFT JOIN system_users u ON u.id=l.actor_id
                WHERE l.order_id IN (%s) ORDER BY l.id
                """.formatted(String.join(",", Collections.nCopies(orderIds.size(), "?"))), (rs, row) -> new Move(
                rs.getLong("order_id"), rs.getString("kind"), rs.getString("from_table_label"),
                rs.getString("to_table_label"), rs.getString("nickname"), rs.getObject("moved_at", LocalDateTime.class)),
                orderIds.toArray());
    }

    /** {@code due} là số còn phải thu, đã trừ phần thu trước đó. */
    record HoldingOrder(Long id, Long tableId, boolean unserved, boolean unpaid, BigDecimal due, LocalDateTime createTime,
                        Long moveId) {
        /** Đơn tồn từ ngày trước. Vẫn giữ bàn cho tới khi thu hoặc hủy, nhưng không cộng vào tiền của khách đang ngồi. */
        boolean old() {
            return DeskTableQuery.old(createTime);
        }
    }

    /** Trống; còn món chưa giao; đã giao hết nhưng còn tiền chưa thu; đã giao và đã thu, chờ dọn bàn. */
    public enum State { EMPTY, SERVING, UNPAID, AWAITING_CLEAR }

    /**
     * {@code due} là tổng còn phải thu, có thể lớn hơn 0 cả khi còn món chưa giao. {@code oldDue} là phần chưa thu của đơn tồn
     * từ ngày trước, không nằm trong {@code due}. {@code since} là giờ đặt đơn đầu tiên.
     */
    public record Table(Long id, String label, boolean enabled, State state, long orderCount, long unservedOrders,
                        long unpaidOrders, String due, String oldDue, LocalDateTime since) {}

    /** {@code oldOrderIds} là các đơn tồn chưa thu. */
    public record Detail(Table table, List<QueuedGuestOrder> orders, List<Move> moves, List<Long> oldOrderIds) {}

    /** {@code kind} là MOVE hoặc MERGE. */
    public record Move(Long orderId, String kind, String fromLabel, String toLabel, String actor, LocalDateTime movedAt) {}
}
