package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Các lần thu của đơn được tách tiền và số ly đã trả của từng dòng món. Nơi gọi đã kiểm tra chi nhánh và khóa đơn khi ghi. */
@Component
@RequiredArgsConstructor
class OrderPayments {
    private final JdbcTemplate jdbc;

    List<Line> lines(Long orderId) {
        return jdbc.query("""
                SELECT i.id, i.title, i.number, i.price, i.cart_info,
                       (SELECT COALESCE(SUM(p.quantity),0) FROM yshop_store_order_payment_item p
                        WHERE p.order_id=i.oid AND p.line_id=i.id) AS paid
                FROM yshop_store_order_cart_info i WHERE i.oid=? ORDER BY i.id
                """, (rs, row) -> {
            var saved = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
            return new Line(rs.getLong("id"), rs.getString("title"), saved == null ? List.of() : saved.optionLabels(),
                    saved == null ? null : saved.note(), rs.getBigDecimal("price").longValueExact(), rs.getInt("number"),
                    rs.getInt("paid"));
        }, orderId);
    }

    List<Payment> list(Long orderId) {
        var items = new HashMap<Long, List<PaidLine>>();
        jdbc.query("""
                SELECT p.payment_id, p.line_id, p.quantity, i.title
                FROM yshop_store_order_payment_item p JOIN yshop_store_order_cart_info i ON i.id=p.line_id
                WHERE p.order_id=? ORDER BY p.line_id
                """, rs -> {
            items.computeIfAbsent(rs.getLong("payment_id"), id -> new ArrayList<>())
                    .add(new PaidLine(rs.getLong("line_id"), rs.getString("title"), rs.getInt("quantity")));
        }, orderId);
        return jdbc.query("""
                SELECT p.id, p.seq, p.method, p.items_amount, p.discount, p.amount, p.tendered, p.request_key, p.request_hash,
                       p.paid_at, u.nickname
                FROM yshop_store_order_payment p LEFT JOIN system_users u ON u.id=p.actor_id
                WHERE p.order_id=? ORDER BY p.seq
                """, (rs, row) -> new Payment(rs.getInt("seq"), rs.getString("method"), rs.getBigDecimal("items_amount"),
                rs.getBigDecimal("discount"), rs.getBigDecimal("amount"), rs.getBigDecimal("tendered"),
                rs.getString("request_key"), rs.getString("request_hash"), rs.getObject("paid_at", LocalDateTime.class),
                rs.getString("nickname"), items.getOrDefault(rs.getLong("id"), List.of())), orderId);
    }

    /** Ghi một lần thu và trả về số thứ tự của nó trong đơn. */
    @Transactional(propagation = Propagation.MANDATORY)
    public int add(Long orderId, Long actorId, Part part, PayTypeEnum method, BigDecimal tendered, LocalDateTime now) {
        int seq = jdbc.queryForObject("SELECT COALESCE(MAX(seq),0)+1 FROM yshop_store_order_payment WHERE order_id=?",
                Integer.class, orderId);
        jdbc.update("""
                INSERT INTO yshop_store_order_payment
                    (order_id, seq, actor_id, method, items_amount, discount, amount, tendered, request_key, request_hash, paid_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, orderId, seq, actorId, method.getValue(), part.items(), part.items().subtract(part.amount()), part.amount(),
                tendered, part.requestKey(), part.requestHash(), now);
        jdbc.batchUpdate("""
                INSERT INTO yshop_store_order_payment_item (payment_id, line_id, order_id, quantity)
                SELECT id, ?, order_id, ? FROM yshop_store_order_payment WHERE order_id=? AND seq=?
                """, part.quantities().entrySet().stream().map(line -> new Object[]{line.getKey(), line.getValue(), orderId, seq}).toList());
        return seq;
    }

    /**
     * Mọi ly chưa trả, thu đúng số tiền còn lại của đơn. Tiền món là phần chưa lần thu nào nhận, vì có thể đã có lần thu theo số
     * tiền mà không gắn với món, như khách chuyển thiếu qua VietQR. Nhờ vậy giảm giá của các lần cộng lại vẫn đúng giảm giá của đơn.
     */
    Part rest(Long orderId, BigDecimal remaining) {
        var quantities = new HashMap<Long, Integer>();
        long gross = 0;
        for (var line : lines(orderId)) {
            gross += line.price() * line.quantity();
            if (line.unpaid() > 0) {
                quantities.put(line.id(), line.unpaid());
            }
        }
        var taken = jdbc.queryForObject("SELECT COALESCE(SUM(items_amount),0) FROM yshop_store_order_payment WHERE order_id=?",
                BigDecimal.class, orderId);
        return new Part(quantities, BigDecimal.valueOf(gross).subtract(taken), remaining, null, null);
    }

    /** Phương thức của cả đơn: giữ đúng tên khi mọi lần thu cùng một cách, ngược lại là {@link PayTypeEnum#MIXED}. */
    String method(Long orderId) {
        var methods = jdbc.queryForList("SELECT DISTINCT method FROM yshop_store_order_payment WHERE order_id=?",
                String.class, orderId);
        return methods.size() == 1 ? methods.get(0) : PayTypeEnum.MIXED.getValue();
    }

    record Line(Long id, String name, List<String> options, String note, long price, int quantity, int paid) {
        int unpaid() {
            return quantity - paid;
        }
    }

    /**
     * {@code items} là tiền món trước giảm giá, {@code amount} là số phải thu. Khóa yêu cầu trống khi thu phần còn lại.
     * {@code quantities} trống khi thu theo số tiền, không theo món.
     */
    record Part(Map<Long, Integer> quantities, BigDecimal items, BigDecimal amount, String requestKey, String requestHash) {}

    record Payment(int seq, String method, BigDecimal items, BigDecimal discount, BigDecimal amount, BigDecimal tendered,
                   String requestKey, String requestHash, LocalDateTime paidAt, String cashier, List<PaidLine> lines) {}

    public record PaidLine(Long lineId, String name, int quantity) {}
}
