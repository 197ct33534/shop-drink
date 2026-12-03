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

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.preparationStatus;

@Service
@RequiredArgsConstructor
public class GuestDeskOrderQuery {
    private static final ErrorCode SHOP_REQUIRED = new ErrorCode(400, "Vui lòng chọn chi nhánh.");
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

    public PageResult<UnpaidGuestOrder> unpaid(Long requestedShop, Long tableId, PageParam page) {
        return orders(requestedShop, tableId, page, " AND paid=0 AND status<>-2", " ORDER BY id DESC");
    }

    public PageResult<UnpaidGuestOrder> history(Long requestedShop, Long tableId, PageParam page) {
        return orders(requestedShop, tableId, page, "", " ORDER BY id DESC");
    }

    public PageResult<QueuedGuestOrder> queue(Long requestedShop, Long tableId, PageParam page) {
        var active = orders(requestedShop, tableId, page, " AND status IN (0, 1, 2)", " ORDER BY id");
        if (active.getList().isEmpty()) {
            return PageResult.empty(active.getTotal());
        }
        var orderIds = active.getList().stream().map(UnpaidGuestOrder::id).toArray();
        var placeholders = String.join(",", Collections.nCopies(orderIds.length, "?"));
        var itemsByOrder = new HashMap<Long, List<QueueItem>>();
        jdbc.query("""
                SELECT oid, title, number, price, cart_info
                FROM yshop_store_order_cart_info
                WHERE oid IN (
                """ + placeholders + ") ORDER BY oid, id", rs -> {
            var snapshot = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
            String sku = snapshot != null && snapshot.sku() != null ? snapshot.sku() : "";
            var options = sku.isEmpty() ? List.<String>of() : List.of(sku.split(",", -1));
            var item = new QueueItem(rs.getString("title"), rs.getInt("number"), sku, options,
                    rs.getBigDecimal("price").toBigIntegerExact().toString());
            itemsByOrder.computeIfAbsent(rs.getLong("oid"), id -> new ArrayList<>()).add(item);
        }, orderIds);

        var rows = active.getList().stream().map(order -> new QueuedGuestOrder(
                order.id(), order.orderId(), order.numberId(), order.shopId(), order.tableId(), order.tableLabel(),
                order.currency(), order.total(), order.preparationStatus(), order.paymentStatus(), order.createTime(),
                itemsByOrder.getOrDefault(order.id(), List.of()))).toList();
        return new PageResult<>(rows, active.getTotal());
    }

    private PageResult<UnpaidGuestOrder> orders(Long requestedShop, Long tableId, PageParam page,
                                               String stateFilter, String ordering) {
        Long shopId = requireShop(requestedShop);
        String where = """
                FROM yshop_store_order
                WHERE shop_id=? AND uid=0 AND guest_table_id IS NOT NULL AND COALESCE(is_system_del,0)=0
                """ + stateFilter;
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
                       currency, pay_price, status, paid, refund_status, create_time
                """ + where + ordering + " LIMIT ? OFFSET ?", (rs, row) -> new UnpaidGuestOrder(
                rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"), rs.getLong("shop_id"),
                rs.getLong("guest_table_id"), rs.getString("guest_table_label"), rs.getString("currency"),
                rs.getBigDecimal("pay_price").toBigIntegerExact().toString(), preparationStatus(rs.getInt("status")),
                rs.getInt("refund_status") == 2 ? "REFUNDED" : rs.getBoolean("paid") ? "PAID" : "UNPAID",
                rs.getObject("create_time", LocalDateTime.class)), parameters.toArray());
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

    private Long assignedShop() {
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
    public record UnpaidGuestOrder(Long id, String orderId, Long numberId, Long shopId, Long tableId,
                                   String tableLabel, String currency, String total, String preparationStatus,
                                   String paymentStatus, LocalDateTime createTime) {}

    public record QueuedGuestOrder(Long id, String orderId, Long numberId, Long shopId, Long tableId,
                                   String tableLabel, String currency, String total, String preparationStatus,
                                   String paymentStatus, LocalDateTime createTime, List<QueueItem> items) {}

    public record QueueItem(String title, int quantity, String sku, List<String> options, String unitPrice) {}
}
