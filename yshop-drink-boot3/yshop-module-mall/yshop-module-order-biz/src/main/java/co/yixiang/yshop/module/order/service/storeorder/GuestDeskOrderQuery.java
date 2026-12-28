package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.service.SecurityFrameworkService;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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

    /** Đơn QR tại bàn trong {@link #history}, cùng thứ tự, kèm món để xuất tệp. Không gồm đơn nhân viên nhập. */
    public List<ExportOrder> exportHistory(Long requestedShop, Long tableId) {
        Long shopId = requireShop(requestedShop);
        return tableId == null ? export(QR_ORDERS, shopId) : export(QR_ORDERS + " AND guest_table_id=?", shopId, tableId);
    }

    /** Toàn bộ đơn của {@link #history}, cùng điều kiện lọc và thứ tự, kèm món để xuất tệp. */
    public List<ExportOrder> exportDeskHistory(Long requestedShop, Long tableId, String source) {
        Long shopId = requireShop(requestedShop);
        String where = deskOrders(source);
        return tableId == null ? export(where, shopId) : export(where + " AND guest_table_id=?", shopId, tableId);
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
        return export(DELIVERY_ORDERS, requireShop(requestedShop));
    }

    private List<ExportOrder> export(String where, Object... parameters) {
        var orders = jdbc.query("""
                SELECT id, order_id, number_id, guest_table_label, pay_price, status, paid, refund_status, pay_type,
                       create_time, pay_time, user_address, guest_delivery_distance_meters, pay_postage,
                       order_source, service_mode, refund_price,
                       (SELECT method FROM yshop_store_guest_cash_ledger ledger
                        WHERE ledger.order_id=yshop_store_order.id AND ledger.event_key='refund') refund_method,
                       (SELECT occurred_at FROM yshop_store_guest_cash_ledger ledger
                        WHERE ledger.order_id=yshop_store_order.id AND ledger.event_key='refund') refund_time,
                       (SELECT name FROM yshop_store_shop shop WHERE shop.id=yshop_store_order.shop_id) shop_name
                """ + where + " ORDER BY id DESC", (rs, row) -> new ExportOrder(
                rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"), rs.getString("shop_name"),
                GuestOrderScope.placeLabel(rs.getString("guest_table_label"), rs.getString("service_mode")),
                rs.getBigDecimal("pay_price"), preparationStatus(rs.getInt("status")),
                paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status")), rs.getString("pay_type"),
                rs.getObject("create_time", LocalDateTime.class), rs.getObject("pay_time", LocalDateTime.class),
                rs.getString("user_address"), rs.getLong("guest_delivery_distance_meters"),
                rs.getBigDecimal("pay_postage"), rs.getString("order_source"), rs.getBigDecimal("refund_price"),
                rs.getString("refund_method"), rs.getObject("refund_time", LocalDateTime.class),
                new ArrayList<>()), parameters);
        var itemsByOrder = new HashMap<Long, List<QueueItem>>();
        orders.forEach(order -> itemsByOrder.put(order.id(), order.items()));
        // Lấy món theo cùng điều kiện, tránh danh sách tham số dài bằng số đơn.
        loadItems(itemsByOrder, "SELECT id " + where, parameters);
        return orders;
    }

    public PageResult<QueuedGuestOrder> queue(Long requestedShop, Long tableId, String source, PageParam page) {
        var active = orders(requestedShop, tableId, source, page, " AND status IN (0, 1, 2)", " ORDER BY id");
        if (active.getList().isEmpty()) {
            return PageResult.empty(active.getTotal());
        }
        var itemsByOrder = new HashMap<Long, List<QueueItem>>();
        active.getList().forEach(order -> itemsByOrder.put(order.id(), new ArrayList<>()));
        loadItems(itemsByOrder);
        var rows = active.getList().stream().map(order -> new QueuedGuestOrder(
                order.id(), order.orderId(), order.numberId(), order.shopId(), order.tableId(), order.tableLabel(),
                order.currency(), order.total(), order.preparationStatus(), order.paymentStatus(), order.createTime(),
                order.paymentMethod(), order.orderSource(), order.serviceMode(), itemsByOrder.get(order.id()))).toList();
        return new PageResult<>(rows, active.getTotal());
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
                SELECT oid, title, number, price, cart_info
                FROM yshop_store_order_cart_info
                WHERE oid IN (
                """ + orderIds + ") ORDER BY oid, id", rs -> {
            var items = itemsByOrder.get(rs.getLong("oid"));
            if (items == null) {
                return; // Đơn vừa đặt sau khi đã đọc danh sách
            }
            var snapshot = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
            String sku = snapshot != null && snapshot.sku() != null ? snapshot.sku() : "";
            var options = snapshot == null ? List.<String>of() : snapshot.optionLabels();
            var item = new QueueItem(rs.getString("title"), rs.getInt("number"), sku, options,
                    rs.getBigDecimal("price").toBigIntegerExact().toString(), snapshot == null ? null : snapshot.note());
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
            where += " AND guest_table_id=?";
            parameters.add(tableId);
        }
        Long count = jdbc.queryForObject("SELECT COUNT(*) " + where, Long.class, parameters.toArray());
        parameters.add(page.getPageSize());
        parameters.add((page.getPageNo() - 1L) * page.getPageSize());
        var orders = jdbc.query("""
                SELECT id, order_id, number_id, shop_id, guest_table_id, guest_table_label,
                       currency, pay_price, status, paid, refund_status, create_time, pay_type, order_source, service_mode
                """ + where + ordering + " LIMIT ? OFFSET ?", (rs, row) -> new UnpaidGuestOrder(
                rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"), rs.getLong("shop_id"),
                rs.getObject("guest_table_id", Long.class),
                GuestOrderScope.placeLabel(rs.getString("guest_table_label"), rs.getString("service_mode")), rs.getString("currency"),
                rs.getBigDecimal("pay_price").toBigIntegerExact().toString(), preparationStatus(rs.getInt("status")),
                paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status")),
                rs.getObject("create_time", LocalDateTime.class), rs.getString("pay_type"),
                rs.getString("order_source"), rs.getString("service_mode")), parameters.toArray());
        return new PageResult<>(orders, count);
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
                              LocalDateTime refundTime, List<QueueItem> items) {}
    /** {@code tableId} trống và {@code tableLabel} là "Mang đi" với đơn mang đi. Đơn chưa phân loại để trống hai trường cuối. */
    public record UnpaidGuestOrder(Long id, String orderId, Long numberId, Long shopId, Long tableId,
                                   String tableLabel, String currency, String total, String preparationStatus,
                                   String paymentStatus, LocalDateTime createTime, String paymentMethod,
                                   String orderSource, String serviceMode) {}

    public record QueuedGuestOrder(Long id, String orderId, Long numberId, Long shopId, Long tableId,
                                   String tableLabel, String currency, String total, String preparationStatus,
                                   String paymentStatus, LocalDateTime createTime, String paymentMethod,
                                   String orderSource, String serviceMode, List<QueueItem> items) {}

    public record QueueItem(String title, int quantity, String sku, List<String> options, String unitPrice, String note) {}
}
