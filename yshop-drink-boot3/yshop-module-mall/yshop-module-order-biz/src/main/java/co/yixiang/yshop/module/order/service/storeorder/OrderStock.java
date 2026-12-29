package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import co.yixiang.yshop.module.product.enums.product.DefaultOption;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static co.yixiang.yshop.module.order.service.storeorder.GuestOrderWriter.hasDefaultSku;

/** Trả lại tồn kho cho món chưa pha khi hủy đơn hoặc hoàn từng món. Nơi gọi đã khóa đơn. */
@Component
@RequiredArgsConstructor
class OrderStock {
    private final JdbcTemplate jdbc;

    /** Trả tồn cho mọi ly chưa hoàn của đơn. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean restore(Long orderId, Long shopId) {
        return restore(shopId, lines(orderId, null));
    }

    /** Trả tồn cho số ly được chọn ở từng dòng. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean restore(Long orderId, Long shopId, Map<Long, Integer> quantities) {
        return restore(shopId, lines(orderId, quantities));
    }

    /** Món đã bị xóa hoặc đổi tùy chọn thì không trả dòng nào, để vẫn hủy và hoàn tiền được. */
    private boolean restore(Long shopId, List<ReservedLine> lines) {
        var transaction = TransactionAspectSupport.currentTransactionStatus();
        Object beforeRestock = transaction.createSavepoint();
        boolean restored = restoreLines(shopId, lines);
        if (!restored) {
            transaction.rollbackToSavepoint(beforeRestock);
        }
        transaction.releaseSavepoint(beforeRestock);
        return restored;
    }

    private List<ReservedLine> lines(Long orderId, Map<Long, Integer> quantities) {
        return jdbc.query("""
                SELECT i.id, i.product_id, i.number, i.cart_info, %s AS returned FROM yshop_store_order_cart_info i WHERE i.oid=?
                """.formatted(GuestOrderScope.RETURNED_CUPS), (rs, row) -> {
            var snapshot = JsonUtils.parseObject(rs.getString("cart_info"), QuoteLine.class);
            int quantity = quantities == null ? rs.getInt("number") - rs.getInt("returned") : quantities.getOrDefault(rs.getLong("id"), 0);
            return quantity == 0 ? null : new ReservedLine(rs.getLong("product_id"), quantity, snapshot == null ? null : snapshot.sku());
        }, orderId).stream().filter(Objects::nonNull).toList();
    }

    private boolean restoreLines(Long shopId, List<ReservedLine> lines) {
        if (lines.isEmpty() || lines.stream().anyMatch(line -> line.sku() == null)) {
            return false;
        }
        lines = lines.stream().sorted(Comparator.comparing(ReservedLine::productId)
                .thenComparing(ReservedLine::sku)).toList();
        for (var line : lines) {
            if (line.quantity() <= 0 || jdbc.update("""
                    UPDATE yshop_store_product SET stock=stock+?, sales=sales-?
                    WHERE id=? AND shop_id=? AND sales>=?
                    """, line.quantity(), line.quantity(), line.productId(), shopId, line.quantity()) != 1) {
                return false;
            }
            // Món không có tùy chọn, kể cả đơn cũ còn lưu giá trị giữ chỗ: trả kho về dòng SKU giữ chỗ nếu món có dòng đó.
            boolean plain = DefaultOption.matches(line.sku());
            if (plain && !hasDefaultSku(jdbc, line.productId())) {
                continue;
            }
            if ((plain ? jdbc.update("""
                    UPDATE yshop_store_product_attr_value SET stock=stock+?, sales=sales-?
                    WHERE product_id=? AND sales>=? AND
                    """ + DefaultOption.SKU_MATCH, line.quantity(), line.quantity(), line.productId(), line.quantity())
                    : jdbc.update("""
                    UPDATE yshop_store_product_attr_value SET stock=stock+?, sales=sales-?
                    WHERE product_id=? AND BINARY sku=BINARY ? AND sales>=?
                    """, line.quantity(), line.quantity(), line.productId(), line.sku(), line.quantity())) != 1) {
                return false;
            }
        }
        return true;
    }

    private record ReservedLine(Long productId, int quantity, String sku) {}
}
