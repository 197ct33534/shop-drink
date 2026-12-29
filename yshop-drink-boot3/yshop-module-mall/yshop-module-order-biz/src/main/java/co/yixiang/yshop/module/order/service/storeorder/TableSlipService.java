package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/**
 * Một phiếu cho nhiều đơn của một bàn. Từng đơn gốc vẫn có số, mã và tiền riêng trên phiếu.
 * Chỉ đọc đơn và ghi nhận lượt in, như {@link OrderSlipService}. Không phải hóa đơn điện tử.
 */
@Service
@RequiredArgsConstructor
public class TableSlipService {
    private static final ErrorCode STALE = new ErrorCode(409, "Đơn của bàn vừa thay đổi. Vui lòng tải lại bàn rồi in.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final OrderPayments payments;
    private final PartialRefundService partialRefunds;

    /** Mọi đơn phải đang phục vụ ở bàn này và chưa hủy. Không đòi bàn chưa dọn, để vẫn in được khi người khác vừa bấm dọn. */
    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót khoản người khác vừa ghi.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Slip print(Long requestedShop, Long tableId, List<Long> orderIds) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        var ids = orderIds.stream().distinct().sorted().toList();
        // Khóa theo thứ tự mã đơn như lúc thu chung. Khóa để hai lần bấm in cùng lúc không cùng ra "bản đầu".
        var parameters = new ArrayList<Object>(List.of(shopId, tableId, tableId));
        parameters.addAll(ids);
        var orders = jdbc.query("""
                SELECT id, order_id, number_id, create_time, total_price, coupon_price, pay_price, collected_price, refund_price,
                       paid, pay_type, pay_time
                FROM yshop_store_order FORCE INDEX (PRIMARY)
                WHERE shop_id=? AND %s AND uid=0 AND %s AND currency='VND' AND status>=0 AND COALESCE(is_system_del,0)=0
                  AND id IN (%s) ORDER BY id FOR UPDATE
                """.formatted(GuestOrderScope.AT_TABLE, GuestOrderScope.DESK, marks(ids)), (rs, row) -> new Order(rs.getLong("id"),
                rs.getString("order_id"), rs.getLong("number_id"), rs.getObject("create_time", LocalDateTime.class),
                rs.getBigDecimal("total_price"), rs.getBigDecimal("coupon_price"), rs.getBigDecimal("pay_price"),
                rs.getBoolean("paid") ? rs.getBigDecimal("pay_price")
                        : rs.getBigDecimal("collected_price") == null ? BigDecimal.ZERO : rs.getBigDecimal("collected_price"),
                rs.getBigDecimal("refund_price"), rs.getString("pay_type"), rs.getObject("pay_time", LocalDateTime.class)),
                parameters.toArray());
        if (orders.size() != ids.size()) {
            throw exception(STALE);
        }

        var now = LocalDateTime.now().withNano(0);
        String printed = printKey(orders);
        long earlier = jdbc.queryForObject("SELECT COUNT(*) FROM yshop_store_receipt_print WHERE order_id=? AND kind=?",
                Long.class, ids.get(0), printed);
        jdbc.batchUpdate("INSERT INTO yshop_store_receipt_print (order_id, kind, actor_id, printed_at) VALUES (?, ?, ?, ?)",
                ids.stream().map(id -> new Object[]{id, printed, actorId, now}).toList());

        var views = orders.stream().map(order -> new OrderPart(order.id(), order.orderId(), order.numberId(), order.createTime(),
                payments.lines(order.id()).stream().map(line -> OrderSlipService.line(line, line.quantity())).toList(),
                money(order.subtotal()), money(order.discount()), money(order.total()), money(order.collected()),
                money(order.total().subtract(order.collected())),
                order.refunded().signum() == 0 ? null : money(order.refunded()),
                order.refunded().signum() == 0 ? null : partialRefunds.views(order.id()))).toList();
        var total = sum(orders, Order::total);
        var collected = sum(orders, Order::collected);
        var refunded = sum(orders, Order::refunded);
        return jdbc.queryForObject("""
                SELECT t.label, s.name, s.address, s.mobile FROM yshop_store_table t LEFT JOIN yshop_store_shop s ON s.id=t.shop_id WHERE t.id=?
                """, (rs, row) -> new Slip(rs.getString("label"), total.compareTo(collected) == 0, earlier, now, rs.getString("name"),
                rs.getString("address"), rs.getString("mobile"), views, money(sum(orders, Order::subtotal)),
                money(sum(orders, Order::discount)), money(total), money(collected), money(total.subtract(collected)),
                refunded.signum() == 0 ? null : money(refunded), receipts(orders)), tableId);
    }

    /**
     * Cùng các đơn, cùng số đã thu và đã hoàn thì là bản in lại. Gọi thêm đơn hoặc vừa thu tiền thì là phiếu mới.
     * Chữ T rồi 15 ký tự đầu của mã băm, vừa cột kind.
     */
    private static String printKey(List<Order> orders) {
        return "T" + DigestUtil.sha256Hex(orders.stream().map(order -> order.id() + ":" + money(order.collected()) + ":"
                + money(order.refunded())).collect(Collectors.joining(","))).substring(0, 15);
    }

    /** Các khoản đã thu của những đơn này. Một lần thu chung là một dòng, kèm tiền khách đưa nếu phiếu có đủ các đơn của lần thu đó. */
    private List<Receipt> receipts(List<Order> orders) {
        var numbers = orders.stream().collect(Collectors.toMap(Order::id, Order::numberId));
        var ids = orders.stream().map(Order::id).toList();
        Map<String, List<Capture>> groups = jdbc.query("""
                SELECT l.id, l.order_id, l.method, l.amount, l.tendered, l.occurred_at, l.table_payment_id,
                       p.amount AS group_amount, p.tendered AS group_tendered, IF(l.actor_id=0, 'payOS tự động', u.nickname) AS cashier
                FROM yshop_store_guest_cash_ledger l
                LEFT JOIN yshop_store_table_payment p ON p.id=l.table_payment_id
                LEFT JOIN system_users u ON u.id=l.actor_id
                WHERE l.event_type='CAPTURE' AND l.order_id IN (%s) ORDER BY l.id
                """.formatted(marks(ids)), (rs, row) -> {
            boolean group = rs.getObject("table_payment_id") != null;
            return new Capture(group ? "T" + rs.getLong("table_payment_id") : "L" + rs.getLong("id"), rs.getLong("order_id"),
                    rs.getString("method"), rs.getBigDecimal("amount"), group ? rs.getBigDecimal("group_amount") : rs.getBigDecimal("amount"),
                    group ? rs.getBigDecimal("group_tendered") : rs.getBigDecimal("tendered"), rs.getString("cashier"),
                    rs.getObject("occurred_at", LocalDateTime.class));
        }, ids.toArray()).stream().collect(Collectors.groupingBy(Capture::group, LinkedHashMap::new, Collectors.toList()));
        var receipts = new ArrayList<Receipt>();
        for (var group : groups.values()) {
            var first = group.get(0);
            var amount = group.stream().map(Capture::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            var tendered = amount.compareTo(first.whole()) == 0 ? first.tendered() : null;
            receipts.add(new Receipt(first.method(), money(amount), tendered == null ? null : money(tendered),
                    tendered == null ? null : money(tendered.subtract(amount)), first.cashier(), first.at(),
                    group.stream().map(capture -> numbers.get(capture.orderId())).distinct().toList()));
        }
        // VietQR mô phỏng không ghi sổ quầy, nên lấy từ đơn.
        var recorded = groups.values().stream().flatMap(List::stream).map(Capture::orderId).collect(Collectors.toSet());
        orders.stream().filter(order -> order.collected().signum() > 0 && !recorded.contains(order.id()))
                .forEach(order -> receipts.add(new Receipt(order.payType(), money(order.collected()), null, null, null, order.payTime(),
                        List.of(order.numberId()))));
        return receipts;
    }

    private static BigDecimal sum(List<Order> orders, Function<Order, BigDecimal> value) {
        return orders.stream().map(value).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String marks(List<Long> ids) {
        return String.join(",", Collections.nCopies(ids.size(), "?"));
    }

    private static String money(BigDecimal value) {
        return value.toBigIntegerExact().toString();
    }

    private record Order(Long id, String orderId, Long numberId, LocalDateTime createTime, BigDecimal subtotal, BigDecimal discount,
                         BigDecimal total, BigDecimal collected, BigDecimal refunded, String payType, LocalDateTime payTime) {}

    /** {@code whole} là tổng của cả lần thu, có thể gồm đơn không nằm trên phiếu. */
    private record Capture(String group, Long orderId, String method, BigDecimal amount, BigDecimal whole, BigDecimal tendered,
                           String cashier, LocalDateTime at) {}

    /** {@code settled} là mọi đơn trên phiếu đã thu đủ. {@code refunded} chỉ có khi đã hoàn món. */
    public record Slip(String place, boolean settled, long earlierPrints, LocalDateTime printedAt, String shopName, String shopAddress,
                       String shopPhone, List<OrderPart> orders, String subtotal, String discount, String total, String collected,
                       String remaining, @JsonInclude(JsonInclude.Include.NON_NULL) String refunded, List<Receipt> receipts) {}

    public record OrderPart(Long id, String orderId, Long numberId, LocalDateTime createTime, List<OrderSlipService.Line> items,
                            String subtotal, String discount, String total, String collected, String remaining,
                            @JsonInclude(JsonInclude.Include.NON_NULL) String refunded,
                            @JsonInclude(JsonInclude.Include.NON_NULL) List<PartialRefundService.RefundView> refunds) {}

    /** Một lần thu. {@code numbers} là số nhận món của các đơn được thu trong lần đó. */
    public record Receipt(String paymentMethod, String amount, String tendered, String change, String cashier, LocalDateTime paidAt,
                          List<Long> numbers) {}
}
