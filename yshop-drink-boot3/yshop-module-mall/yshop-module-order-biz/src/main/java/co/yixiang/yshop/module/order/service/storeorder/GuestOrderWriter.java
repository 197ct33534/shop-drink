package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.module.order.dal.dataobject.ordernumber.OrderNumberDO;
import co.yixiang.yshop.module.order.dal.mysql.ordernumber.OrderNumberMapper;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService;
import co.yixiang.yshop.module.product.enums.product.DefaultOption;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.UUID;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/** Phần dùng chung khi ghi đơn QR, đơn giao hàng và đơn tại quầy. Luôn chạy trong giao dịch của nơi gọi. */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class GuestOrderWriter {
    private static final ErrorCode CART_CHANGED = new ErrorCode(StoreTableQuoteService.ITEM_UNAVAILABLE_CODE,
            "Món {} vừa hết hàng hoặc đổi giá.");

    private final JdbcTemplate jdbc;
    private final OrderNumberMapper orderNumbers;

    public record OrderIdentity(String orderId, Long numberId) {}

    /** Cấp mã đơn và số gọi món. */
    public OrderIdentity nextOrder() {
        String orderId = UUID.randomUUID().toString().replace("-", "");
        var number = OrderNumberDO.builder().orderId(orderId).build();
        orderNumbers.insert(number);
        return new OrderIdentity(orderId, number.getId());
    }

    /** Giữ tồn theo cùng một thứ tự khóa cho mọi đơn. */
    public void reserve(StoreTableQuoteService.Quote quote) {
        quote.items().stream()
                .sorted(Comparator.comparing(StoreTableQuoteService.QuoteLine::productId)
                        .thenComparing(StoreTableQuoteService.QuoteLine::sku))
                .forEach(line -> reserve(quote.shopId(), line));
    }

    /** Lưu món, giá và tùy chọn tại thời điểm bán, kèm dòng lịch sử đầu tiên của đơn. */
    public void saveSnapshots(String orderId, StoreTableQuoteService.Quote quote, String message, LocalDateTime now) {
        Long id = jdbc.queryForObject("SELECT id FROM yshop_store_order WHERE order_id=? AND uid=0",
                Long.class, orderId);
        for (var line : quote.items()) {
            jdbc.update("""
                    INSERT INTO yshop_store_order_cart_info
                        (oid, order_id, product_id, cart_info, title, number, price, spec)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, orderId, line.productId(), JsonUtils.toJsonString(line), line.name(),
                    line.quantity(), new BigDecimal(line.unitPrice()), line.sku().replace(',', '|'));
        }
        jdbc.update("""
                INSERT INTO yshop_store_order_status (oid, change_type, change_message, change_time)
                VALUES (?, ?, ?, ?)
                """, id, "create_order", message, now);
    }

    private void reserve(Long shopId, StoreTableQuoteService.QuoteLine line) {
        var price = new BigDecimal(line.unitPrice());
        // Món không có tùy chọn giữ giá và tồn kho trên dòng SKU giữ chỗ. Món không có dòng đó thì theo giá của món.
        boolean plain = DefaultOption.matches(line.sku());
        boolean priced = !plain || hasDefaultSku(jdbc, line.productId());
        if (jdbc.update("""
                UPDATE yshop_store_product
                SET stock=stock-?, sales=sales+?
                WHERE id=? AND shop_id=? AND deleted=b'0' AND is_show=1 AND stock>=?
                      AND (? OR price=?)
                """, line.quantity(), line.quantity(), line.productId(), shopId, line.quantity(),
                priced, price) != 1) {
            throw exception(CART_CHANGED, line.name());
        }
        if (priced && (plain ? jdbc.update("""
                UPDATE yshop_store_product_attr_value
                SET stock=stock-?, sales=sales+?
                WHERE product_id=? AND stock>=? AND price=? AND
                """ + DefaultOption.SKU_MATCH, line.quantity(), line.quantity(), line.productId(), line.quantity(), price)
                : jdbc.update("""
                UPDATE yshop_store_product_attr_value
                SET stock=stock-?, sales=sales+?
                WHERE product_id=? AND BINARY sku=BINARY ? AND stock>=? AND price=?
                """, line.quantity(), line.quantity(), line.productId(), line.sku(), line.quantity(), price)) != 1) {
            throw exception(CART_CHANGED, line.name());
        }
    }

    /** Món có dòng SKU giữ chỗ, tức là món không có tùy chọn lưu qua trang quản trị. */
    public static boolean hasDefaultSku(JdbcTemplate jdbc, Long productId) {
        Integer rows = jdbc.queryForObject("SELECT COUNT(*) FROM yshop_store_product_attr_value WHERE product_id=? AND "
                + DefaultOption.SKU_MATCH, Integer.class, productId);
        return rows != null && rows > 0;
    }
}
