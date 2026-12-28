package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.product.controller.app.tablequote.AppStoreTableQuoteController.ItemRequest;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService;
import co.yixiang.yshop.module.store.config.ShopIds;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.paymentStatus;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.preparationStatus;

/** Báo giá và tạo đơn do nhân viên nhập tại quầy, ngồi tại bàn hoặc mang đi. */
@Service
public class CounterOrderService {
    public static final String DINE_IN = "DINE_IN";
    public static final String PICKUP = "PICKUP";
    private static final int LOCK_WAIT_SECONDS = 10;
    private static final ErrorCode DISABLED = new ErrorCode(403, "Chi nhánh chưa bật bán tại quầy.");
    private static final ErrorCode SHOP_CLOSED = new ErrorCode(1009000105, "Chi nhánh đang tạm ngừng nhận đơn.");
    private static final ErrorCode TABLE_REQUIRED = new ErrorCode(400, "Vui lòng chọn bàn.");
    private static final ErrorCode TABLE_NOT_ALLOWED = new ErrorCode(400, "Đơn mang đi không gắn với bàn.");
    private static final ErrorCode TABLE_UNAVAILABLE = new ErrorCode(404, "Bàn không thuộc chi nhánh hoặc đã ngừng sử dụng.");
    private static final ErrorCode STALE_PRICE = new ErrorCode(1009000101, "Giá đã thay đổi. Vui lòng xem lại báo giá.");
    private static final ErrorCode REQUEST_CHANGED = new ErrorCode(409, "Mã yêu cầu đã được dùng cho một đơn có nội dung khác.");
    // Mã riêng: lần gửi trước có thể đã thành công, nên màn hình phải giữ giỏ và gửi lại đúng yêu cầu đó.
    private static final ErrorCode BUSY = new ErrorCode(1009000104, "Đơn này đang được xử lý. Vui lòng gửi lại.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final StoreTableQuoteService quotes;
    private final GuestOrderWriter writer;
    private final RedissonClient redisson;
    private final TransactionTemplate transaction;
    private final ShopIds enabledShops;

    public CounterOrderService(JdbcTemplate jdbc, GuestDeskOrderQuery guestOrders, StoreTableQuoteService quotes,
                               GuestOrderWriter writer, RedissonClient redisson, TransactionTemplate transaction,
                               @Value("${YSHOP_COUNTER_ORDER_SHOP_IDS:}") String enabledShops) {
        this.jdbc = jdbc;
        this.guestOrders = guestOrders;
        this.quotes = quotes;
        this.writer = writer;
        this.redisson = redisson;
        this.transaction = transaction;
        this.enabledShops = ShopIds.parse("YSHOP_COUNTER_ORDER_SHOP_IDS", enabledShops);
    }

    /** Các chi nhánh đã bật bán tại quầy mà nhân viên này được giao. */
    public List<GuestDeskOrderQuery.ShopChoice> shops() {
        return guestOrders.shops().stream().filter(shop -> enabledShops.contains(shop.id())).toList();
    }

    Long requireOpenShop(Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        openShopName(shopId);
        return shopId;
    }

    public CounterQuote quote(Long requestedShop, String serviceMode, Long tableId, List<ItemRequest> items) {
        Long shopId = requireOpenShop(requestedShop);
        var table = table(shopId, serviceMode, tableId, false);
        var quote = quotes.quoteCounter(shopId, items);
        return new CounterQuote(shopId, serviceMode, table.id(), GuestOrderScope.placeLabel(table.label(), serviceMode),
                quote.currency(), quote.items(), quote.total());
    }

    public CounterOrder create(Long requestedShop, String serviceMode, Long tableId, List<ItemRequest> items,
                               String requestId, String expectedTotal) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        String key = DigestUtil.sha256Hex(requestId);
        String digest = DigestUtil.sha256Hex(JsonUtils.toJsonString(
                List.of(serviceMode, tableId == null ? "" : tableId, expectedTotal, items)));
        // Các lần gửi lại của cùng một yêu cầu xếp hàng ở đây, trước khi đọc đơn cũ và giữ tồn. Không khóa dòng chi nhánh,
        // vì đơn QR đọc dòng đó sau khi đã khóa món. Khóa duy nhất trong bảng đơn là lớp chặn cuối.
        RLock lock = redisson.getLock("order:counter:" + shopId + ":" + key);
        acquire(lock);
        try {
            return transaction.execute(status -> {
                var existing = find(shopId, key, digest);
                return existing != null ? existing
                        : save(shopId, actorId, serviceMode, tableId, items, expectedTotal, key, digest);
            });
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private CounterOrder save(Long shopId, Long actorId, String serviceMode, Long tableId, List<ItemRequest> items,
                              String expectedTotal, String key, String digest) {
        String shopName = openShopName(shopId);
        var table = table(shopId, serviceMode, tableId, true);
        var quote = quotes.quoteCounter(shopId, items);
        if (!quote.total().equals(expectedTotal)) {
            throw exception(STALE_PRICE);
        }
        writer.reserve(quote);
        var order = writer.nextOrder();
        var now = LocalDateTime.now();
        jdbc.update("""
                INSERT INTO yshop_store_order
                    (order_id, shop_id, shop_name, uid, total_num, total_price, coupon_price, pay_price,
                     pay_type, order_type, mark, cost, number_id, create_time, update_time,
                     guest_table_id, guest_table_label, currency, order_source, service_mode,
                     counter_actor_id, counter_request_key, counter_request_hash)
                VALUES (?, ?, ?, 0, ?, ?, 0, ?, 'cash', ?, '', 0, ?, ?, ?, ?, ?, 'VND', 'COUNTER', ?, ?, ?, ?)
                """, order.orderId(), shopId, shopName,
                quote.items().stream().mapToInt(StoreTableQuoteService.QuoteLine::quantity).sum(),
                new BigDecimal(quote.subtotal()), new BigDecimal(quote.total()),
                PICKUP.equals(serviceMode) ? "takein" : "desk", order.numberId(), now, now,
                table.id(), table.label(), serviceMode, actorId, key, digest);
        writer.saveSnapshots(order.orderId(), quote, "Nhân viên đã tạo đơn tại quầy", now);
        return find(shopId, key, digest);
    }

    private CounterOrder find(Long shopId, String key, String digest) {
        return jdbc.query("""
                SELECT id, order_id, number_id, shop_id, service_mode, %s AS table_id, %s AS table_label, currency,
                       pay_price, collected_price, status, paid, refund_status, create_time, counter_request_hash
                FROM yshop_store_order WHERE shop_id=? AND counter_request_key=?
                """.formatted(GuestOrderScope.SERVING_ID, GuestOrderScope.SERVING_LABEL), (rs, row) -> {
            if (!digest.equals(rs.getString("counter_request_hash"))) {
                throw exception(REQUEST_CHANGED);
            }
            String mode = rs.getString("service_mode");
            var collected = rs.getBigDecimal("collected_price");
            return new CounterOrder(rs.getLong("id"), rs.getString("order_id"), rs.getLong("number_id"),
                    rs.getLong("shop_id"), mode, rs.getObject("table_id", Long.class),
                    GuestOrderScope.placeLabel(rs.getString("table_label"), mode), rs.getString("currency"),
                    rs.getBigDecimal("pay_price").toBigIntegerExact().toString(), preparationStatus(rs.getInt("status")),
                    paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status"), collected != null),
                    rs.getObject("create_time", LocalDateTime.class),
                    collected == null ? null : rs.getBigDecimal("pay_price").subtract(collected).toBigIntegerExact().toString());
        }, shopId, key).stream().findFirst().orElse(null);
    }

    private String openShopName(Long shopId) {
        if (!enabledShops.contains(shopId)) {
            throw exception(DISABLED);
        }
        return jdbc.queryForList("SELECT name FROM yshop_store_shop WHERE id=? AND status=1 AND deleted=b'0'",
                String.class, shopId).stream().findFirst().orElseThrow(() -> exception(SHOP_CLOSED));
    }

    private Table table(Long shopId, String serviceMode, Long tableId, boolean lock) {
        if (PICKUP.equals(serviceMode)) {
            if (tableId != null) {
                throw exception(TABLE_NOT_ALLOWED);
            }
            return new Table(null, null);
        }
        if (tableId == null) {
            throw exception(TABLE_REQUIRED);
        }
        // Khóa bàn trước món, cùng thứ tự với đơn QR.
        return jdbc.query("SELECT id, label FROM yshop_store_table WHERE id=? AND shop_id=? AND enabled=b'1'"
                        + (lock ? " FOR UPDATE" : ""), (rs, row) -> new Table(rs.getLong("id"), rs.getString("label")),
                tableId, shopId).stream().findFirst().orElseThrow(() -> exception(TABLE_UNAVAILABLE));
    }

    private static void acquire(RLock lock) {
        try {
            if (!lock.tryLock(LOCK_WAIT_SECONDS, TimeUnit.SECONDS)) {
                throw exception(BUSY);
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw exception(BUSY);
        }
    }

    private record Table(Long id, String label) {}

    public record CounterQuote(Long shopId, String serviceMode, Long tableId, String tableLabel, String currency,
                               List<StoreTableQuoteService.QuoteLine> items, String total) {}

    /** {@code remaining} chỉ có khi đơn được tách tiền. */
    public record CounterOrder(Long id, String orderId, Long numberId, Long shopId, String serviceMode, Long tableId,
                               String tableLabel, String currency, String total, String preparationStatus,
                               String paymentStatus, LocalDateTime createTime,
                               @JsonInclude(JsonInclude.Include.NON_NULL) String remaining) {}
}
