package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.service.SecurityFrameworkService;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.paymentStatus;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.preparationStatus;

@Service
@RequiredArgsConstructor
public class GuestDeskOrderQuery {
    private static final ErrorCode SHOP_REQUIRED = new ErrorCode(400, "Vui lòng chọn chi nhánh.");
    private static final String GUEST_ORDERS = """
            FROM yshop_store_order
            WHERE shop_id=? AND uid=0 AND COALESCE(is_system_del,0)=0 AND\s""";
    private static final String DESK_ORDERS = GUEST_ORDERS + GuestOrderScope.DESK;
    private static final String QR_ORDERS = GUEST_ORDERS + GuestOrderScope.QR;
    private static final String DELIVERY_ORDERS = GUEST_ORDERS + GuestOrderScope.DELIVERY + " AND currency='VND'";
    private static final String ORDER_COLUMNS = """
            SELECT id, order_id, number_id, shop_id, %s AS table_id, %s AS table_label,
                   IF(serving_table_id IS NULL, NULL, guest_table_label) AS original_table_label,
                   currency, pay_price, collected_price, refund_price, status, paid, refund_status, create_time, pay_type,
                   order_source, service_mode
            """.formatted(GuestOrderScope.SERVING_ID, GuestOrderScope.SERVING_LABEL);
    private final JdbcTemplate jdbc;
    private final SecurityFrameworkService securityService;

    public List<ShopChoice> shops() {
        Long assigned = assignedShop();
        String sql = "SELECT id, name FROM yshop_store_shop WHERE deleted=b'0'";
        if (assigned != null) {
            return jdbc.query(sql + " AND id=?", (rs, row) -> new ShopChoice(rs.getLong(1), rs.getString(2)), assigned);
        }
        return jdbc.query(sql + " ORDER BY id", (rs, row) -> new ShopChoice(rs.getLong(1), rs.getString(2)));
    }

    public List<TableChoice> tables(Long requestedShop) {
        return jdbc.query("""
                SELECT id, label, enabled
                FROM yshop_store_table WHERE shop_id=?
                ORDER BY label, id
                """, (rs, row) -> new TableChoice(rs.getLong(1), rs.getString(2), rs.getBoolean(3)),
                requireShop(requestedShop));
    }

    public PageResult<UnpaidGuestOrder> unpaid(Long requestedShop, Long tableId, String source, PageParam page) {
        return orders(requestedShop, tableId, source, page, " AND paid=0 AND status<>-2", " ORDER BY id DESC");
    }

    public PageResult<UnpaidGuestOrder> history(Long requestedShop, Long tableId, String source, PageParam page) {
        return orders(requestedShop, tableId, source, page, "", " ORDER BY id DESC");
    }

    public PageResult<DeliveryOrder> deliveryHistory(Long requestedShop, PageParam page) {
        Long shopId = requireShop(requestedShop);
        Long count = jdbc.queryForObject("SELECT COUNT(*) " + DELIVERY_ORDERS, Long.class, shopId);
        var orders = jdbc.query("""
                SELECT id, order_id, number_id, shop_id, currency, pay_price, status, paid, refund_status,
                       create_time, user_address, guest_delivery_distance_meters, pay_postage, pay_type
                """ + DELIVERY_ORDERS + " ORDER BY id DESC LIMIT ? OFFSET ?", (rs, row) -> new DeliveryOrder(
                rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"), rs.getLong("shop_id"),
                rs.getString("currency"), rs.getBigDecimal("pay_price").toBigIntegerExact().toString(),
                preparationStatus(rs.getInt("status")),
                paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status")),
                rs.getObject("create_time", LocalDateTime.class), rs.getString("user_address"),
                rs.getLong("guest_delivery_distance_meters"), rs.getBigDecimal("pay_postage").toBigIntegerExact().toString(),
                rs.getString("pay_type"), new ArrayList<>()), shopId, page.getPageSize(),
                (page.getPageNo() - 1L) * page.getPageSize());
        var itemsByOrder = new HashMap<Long, List<QueueItem>>();
        orders.forEach(order -> itemsByOrder.put(order.id(), order.items()));
        loadItems(itemsByOrder);
        return new PageResult<>(orders, count);
    }

    /** Đơn QR tại bàn, cùng thứ tự với {@link #history}, kèm món để xuất tệp. Ghi và lọc theo bàn gốc như biên nhận của khách. */
    public List<ExportOrder> exportHistory(Long requestedShop, Long tableId) {
        Long shopId = requireShop(requestedShop);
        return tableId == null ? export("guest_table_label", QR_ORDERS, shopId)
                : export("guest_table_label", QR_ORDERS + " AND guest_table_id=?", shopId, tableId);
    }

    /** Toàn bộ đơn của {@link #history}, cùng điều kiện lọc và thứ tự, kèm món để xuất tệp. */
    public List<ExportOrder> exportDeskHistory(Long requestedShop, Long tableId, String source) {
        Long shopId = requireShop(requestedShop);
        String where = deskOrders(source);
        return tableId == null ? export(GuestOrderScope.SERVING_LABEL, where, shopId)
                : export(GuestOrderScope.SERVING_LABEL, where + " AND " + GuestOrderScope.AT_TABLE, shopId, tableId, tableId);
    }

    /** {@code source} là QR, COUNTER hoặc để trống cho mọi đơn quầy phục vụ. */
    private static String deskOrders(String source) {
        if (source == null || source.isEmpty()) {
            return DESK_ORDERS;
        }
        return "QR".equals(source) ? QR_ORDERS : DESK_ORDERS + " AND order_source='COUNTER'";
    }

    /** Toàn bộ đơn của {@link #deliveryHistory}, cùng điều kiện lọc và thứ tự, kèm món để xuất tệp. */
    public List<ExportOrder> exportDeliveryHistory(Long requestedShop) {
        return export("guest_table_label", DELIVERY_ORDERS, requireShop(requestedShop));
    }

    private List<ExportOrder> export(String tableLabel, String where, Object... parameters) {
        var orders = jdbc.query("""
                SELECT id, order_id, number_id, %s AS table_label, pay_price, status, paid, refund_status, pay_type,
                       create_time, pay_time, user_address, guest_delivery_distance_meters, pay_postage,
                       order_source, service_mode, refund_price, collected_price,
                       %s,
                       (SELECT name FROM yshop_store_shop shop WHERE shop.id=yshop_store_order.shop_id) shop_name
                """.formatted(tableLabel, GuestOrderScope.refund("yshop_store_order.id")) + where + " ORDER BY id DESC", (rs, row) -> new ExportOrder(
                rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"), rs.getString("shop_name"),
                GuestOrderScope.placeLabel(rs.getString("table_label"), rs.getString("service_mode")),
                rs.getBigDecimal("pay_price"), preparationStatus(rs.getInt("status")),
                paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status"), rs.getBigDecimal("collected_price") != null),
                rs.getString("pay_type"),
                rs.getObject("create_time", LocalDateTime.class), rs.getObject("pay_time", LocalDateTime.class),
                rs.getString("user_address"), rs.getLong("guest_delivery_distance_meters"),
                rs.getBigDecimal("pay_postage"), rs.getString("order_source"), rs.getBigDecimal("refund_price"),
                rs.getString("refund_method"), rs.getObject("refund_time", LocalDateTime.class),
                rs.getBigDecimal("collected_price"), new ArrayList<>(), new ArrayList<>()), parameters);
        var itemsByOrder = new HashMap<Long, List<QueueItem>>();
        orders.forEach(order -> itemsByOrder.put(order.id(), order.items()));
        // Lấy món theo cùng điều kiện, tránh danh sách tham số dài bằng số đơn.
        loadItems(itemsByOrder, "SELECT id " + where, parameters);
        if (orders.stream().anyMatch(order -> order.collected() != null)) {
            var methods = collectedBy("SELECT id " + where, parameters);
            orders.forEach(order -> order.collectedBy().addAll(methods.getOrDefault(order.id(), List.of())));
        }
        return orders;
    }

    public PageResult<QueuedGuestOrder> queue(Long requestedShop, Long tableId, String source, PageParam page) {
        var active = orders(requestedShop, tableId, source, page, " AND status IN (0, 1, 2)", " ORDER BY id");
        if (active.getList().isEmpty()) {
            return PageResult.empty(active.getTotal());
        }
        return new PageResult<>(withItems(active.getList()), active.getTotal());
    }

    /** Các đơn cho trước kèm món, theo thứ tự đặt. Nơi gọi đã kiểm tra chi nhánh. */
    List<QueuedGuestOrder> withItems(Long shopId, List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return List.of();
        }
        var parameters = new ArrayList<Object>(List.of(shopId));
        parameters.addAll(orderIds);
        return withItems(withPayments(jdbc.query(ORDER_COLUMNS + DESK_ORDERS + " AND id IN ("
                + String.join(",", Collections.nCopies(orderIds.size(), "?")) + ") ORDER BY id",
                GuestDeskOrderQuery::order, parameters.toArray())));
    }

    private List<QueuedGuestOrder> withItems(List<UnpaidGuestOrder> orders) {
        var itemsByOrder = new HashMap<Long, List<QueueItem>>();
        orders.forEach(order -> itemsByOrder.put(order.id(), new ArrayList<>()));
        loadItems(itemsByOrder);
        return orders.stream().map(order -> new QueuedGuestOrder(
                order.id(), order.orderId(), order.numberId(), order.shopId(), order.tableId(), order.tableLabel(),
                order.currency(), order.total(), order.preparationStatus(), order.paymentStatus(), order.createTime(),
                order.paymentMethod(), order.orderSource(), order.serviceMode(), order.originalTableLabel(),
                order.collected(), order.remaining(), order.collectedBy(), order.refunded(), itemsByOrder.get(order.id()))).toList();
    }

    /** Thêm số đã thu theo từng phương thức cho các đơn được tách tiền. Đơn thu một lần giữ nguyên. */
    private List<UnpaidGuestOrder> withPayments(List<UnpaidGuestOrder> orders) {
        var split = orders.stream().filter(order -> order.collected() != null).map(UnpaidGuestOrder::id).toArray();
        if (split.length == 0) {
            return orders;
        }
        var methods = collectedBy(String.join(",", Collections.nCopies(split.length, "?")), split);
        return orders.stream().map(order -> order.collected() == null ? order
                : order.paidBy(methods.getOrDefault(order.id(), List.of()))).toList();
    }

    private Map<Long, List<MethodAmount>> collectedBy(String orderIds, Object... parameters) {
        var methods = new HashMap<Long, List<MethodAmount>>();
        jdbc.query("""
                SELECT order_id, method, SUM(amount) AS amount FROM yshop_store_order_payment
                WHERE order_id IN (
                """ + orderIds + ") GROUP BY order_id, method ORDER BY order_id, MIN(seq)", rs -> {
            methods.computeIfAbsent(rs.getLong("order_id"), id -> new ArrayList<>())
                    .add(new MethodAmount(rs.getString("method"), rs.getBigDecimal("amount").toBigIntegerExact().toString()));
        }, parameters);
        return methods;
    }

    private void loadItems(Map<Long, List<QueueItem>> itemsByOrder) {
        if (itemsByOrder.isEmpty()) {
            return;
        }
        var orderIds = itemsByOrder.keySet().toArray();
        loadItems(itemsByOrder, String.join(",", Collections.nCopies(orderIds.length, "?")), orderIds);
    }

    private void loadItems(Map<Long, List<QueueItem>> itemsByOrder, String orderIds, Object... parameters) {
        jdbc.query("""
                SELECT i.oid, i.title, i.number, i.price, i.cart_info, %s AS returned
                FROM yshop_store_order_cart_info i
                WHERE i.oid IN (
                """.formatted(GuestOrderScope.RETURNED_CUPS) + orderIds + ") ORDER BY i.oid, i.id", rs -> {
            var items = itemsByOrder.get(rs.getLong("oid"));
            if (items == null) {
                return; // Đơn vừa đặt sau khi đã đọc danh sách
            }
            var snapshot = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
            String sku = snapshot != null && snapshot.sku() != null ? snapshot.sku() : "";
            var options = snapshot == null ? List.<String>of() : snapshot.optionLabels();
            var item = new QueueItem(rs.getString("title"), rs.getInt("number"), sku, options,
                    rs.getBigDecimal("price").toBigIntegerExact().toString(), snapshot == null ? null : snapshot.note(),
                    rs.getInt("returned") == 0 ? null : rs.getInt("returned"));
            items.add(item);
        }, parameters);
    }

    private PageResult<UnpaidGuestOrder> orders(Long requestedShop, Long tableId, String source, PageParam page,
                                               String stateFilter, String ordering) {
        Long shopId = requireShop(requestedShop);
        String where = deskOrders(source) + stateFilter;
        List<Object> parameters = new ArrayList<>();
        parameters.add(shopId);
        if (tableId != null) {
            where += " AND " + GuestOrderScope.AT_TABLE;
            parameters.add(tableId);
            parameters.add(tableId);
        }
        Long count = jdbc.queryForObject("SELECT COUNT(*) " + where, Long.class, parameters.toArray());
        parameters.add(page.getPageSize());
        parameters.add((page.getPageNo() - 1L) * page.getPageSize());
        var orders = jdbc.query(ORDER_COLUMNS + where + ordering + " LIMIT ? OFFSET ?",
                GuestDeskOrderQuery::order, parameters.toArray());
        return new PageResult<>(withPayments(orders), count);
    }

    private static UnpaidGuestOrder order(ResultSet rs, int row) throws SQLException {
        var collected = rs.getBigDecimal("collected_price");
        return new UnpaidGuestOrder(
                rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"), rs.getLong("shop_id"),
                rs.getObject("table_id", Long.class),
                GuestOrderScope.placeLabel(rs.getString("table_label"), rs.getString("service_mode")), rs.getString("currency"),
                rs.getBigDecimal("pay_price").toBigIntegerExact().toString(), preparationStatus(rs.getInt("status")),
                paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status"), collected != null),
                rs.getObject("create_time", LocalDateTime.class), rs.getString("pay_type"),
                rs.getString("order_source"), rs.getString("service_mode"), rs.getString("original_table_label"),
                collected == null ? null : collected.toBigIntegerExact().toString(),
                collected == null ? null : rs.getBigDecimal("pay_price").subtract(collected).toBigIntegerExact().toString(), null,
                rs.getBigDecimal("refund_price").signum() == 0 ? null : rs.getBigDecimal("refund_price").toBigIntegerExact().toString());
    }

    public Long requireShop(Long requestedShop) {
        Long assigned = assignedShop();
        if (assigned != null) {
            if (requestedShop != null && !assigned.equals(requestedShop)) {
                throw exception(FORBIDDEN);
            }
            return assigned;
        }
        if (requestedShop == null) {
            throw exception(SHOP_REQUIRED);
        }
        return requestedShop;
    }

    Long assignedShop() {
        var user = SecurityFrameworkUtils.getLoginUser();
        if (user == null) {
            throw exception(FORBIDDEN);
        }
        Long shopId = user.getShopId();
        if (shopId != null && shopId > 0) {
            return shopId;
        }
        if (!securityService.hasRole("super_admin")) {
            throw exception(FORBIDDEN);
        }
        return null;
    }

    public record ShopChoice(Long id, String name) {}
    public record TableChoice(Long id, String label, boolean enabled) {}

    public record DeliveryOrder(Long id, String orderId, Long numberId, Long shopId,
                                String currency, String total, String preparationStatus, String paymentStatus,
                                LocalDateTime createTime, String address, long distanceMeters, String deliveryFee,
                                String paymentMethod, List<QueueItem> items) {}
    public record ExportOrder(Long id, String orderId, Long numberId, String shopName, String tableLabel,
                              BigDecimal total, String preparationStatus, String paymentStatus, String paymentMethod,
                              LocalDateTime createTime, LocalDateTime payTime, String address, long distanceMeters,
                              BigDecimal deliveryFee, String orderSource, BigDecimal refunded, String refundMethod,
                              LocalDateTime refundTime, BigDecimal collected, List<MethodAmount> collectedBy,
                              List<QueueItem> items) {}

    public record MethodAmount(String method, String amount) {}

    /**
     * {@code tableId} và {@code tableLabel} là bàn đang phục vụ. Với đơn mang đi, mã trống và tên là "Mang đi".
     * {@code originalTableLabel} chỉ có khi đơn đã chuyển khỏi bàn gốc. Đơn chưa phân loại để trống nguồn và cách phục vụ.
     * {@code collected}, {@code remaining} và {@code collectedBy} chỉ có khi đơn được tách tiền.
     * {@code refunded} là tổng đã trả lại khách, chỉ có khi đã hoàn. Đơn còn hiệu lực mà có số này là đơn đã hoàn một phần.
     */
    public record UnpaidGuestOrder(Long id, String orderId, Long numberId, Long shopId, Long tableId,
                                   String tableLabel, String currency, String total, String preparationStatus,
                                   String paymentStatus, LocalDateTime createTime, String paymentMethod,
                                   String orderSource, String serviceMode,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String originalTableLabel,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String collected,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String remaining,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) List<MethodAmount> collectedBy,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String refunded) {
        // Đơn thu dở luôn lưu "nhiều phương thức". Khi mới có một cách trả thì ghi đúng cách đó.
        private UnpaidGuestOrder paidBy(List<MethodAmount> methods) {
            return new UnpaidGuestOrder(id, orderId, numberId, shopId, tableId, tableLabel, currency, total, preparationStatus,
                    paymentStatus, createTime, methods.size() == 1 ? methods.get(0).method() : paymentMethod, orderSource,
                    serviceMode, originalTableLabel, collected, remaining, methods, refunded);
        }
    }

    public record QueuedGuestOrder(Long id, String orderId, Long numberId, Long shopId, Long tableId,
                                   String tableLabel, String currency, String total, String preparationStatus,
                                   String paymentStatus, LocalDateTime createTime, String paymentMethod,
                                   String orderSource, String serviceMode,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String originalTableLabel,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String collected,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String remaining,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) List<MethodAmount> collectedBy,
                                   @JsonInclude(JsonInclude.Include.NON_NULL) String refunded,
                                   List<QueueItem> items) {}

    /** {@code quantity} là số ly khách đặt. {@code returned} là số ly đã hoàn trong đó, chỉ có khi đã hoàn, và không phải pha nữa. */
    public record QueueItem(String title, int quantity, String sku, List<String> options, String unitPrice, String note,
                            @JsonInclude(JsonInclude.Include.NON_NULL) Integer returned) {}
}
