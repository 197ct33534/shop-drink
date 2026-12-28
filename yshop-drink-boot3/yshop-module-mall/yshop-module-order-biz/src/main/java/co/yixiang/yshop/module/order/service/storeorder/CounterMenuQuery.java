package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.module.product.enums.product.DefaultOption;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thực đơn cho màn bán tại quầy: mọi nhóm, món, tùy chọn và tồn trong một lần tải, để thu ngân chọn món không phải chờ mạng.
 * Chỉ dùng để chọn. Giá và tồn được {@link CounterOrderService} kiểm tra lại khi gửi đơn.
 */
@Service
@RequiredArgsConstructor
public class CounterMenuQuery {
    private static final String ON_SALE = "p.shop_id=? AND p.is_show=1 AND p.deleted=b'0'";

    private final JdbcTemplate jdbc;
    private final CounterOrderService counterOrders;

    public Menu menu(Long requestedShop) {
        Long shopId = counterOrders.requireOpenShop(requestedShop);
        var groups = new HashMap<Long, List<OptionGroup>>();
        jdbc.query("SELECT a.product_id, a.attr_name, a.attr_values FROM yshop_store_product_attr a"
                + " JOIN yshop_store_product p ON p.id=a.product_id WHERE " + ON_SALE + " ORDER BY a.id", rs -> {
            groups.computeIfAbsent(rs.getLong("product_id"), id -> new ArrayList<>())
                    .add(new OptionGroup(rs.getString("attr_name"), List.of(rs.getString("attr_values").split(",", -1))));
        }, shopId);
        var prices = new HashMap<Long, List<Variant>>();
        jdbc.query("SELECT v.product_id, v.sku, v.price, LEAST(v.stock, p.stock) AS stock FROM yshop_store_product_attr_value v"
                + " JOIN yshop_store_product p ON p.id=v.product_id WHERE " + ON_SALE + " ORDER BY v.id", rs -> {
            prices.computeIfAbsent(rs.getLong("product_id"), id -> new ArrayList<>())
                    .add(new Variant(rs.getString("sku"), vnd(rs.getBigDecimal("price")), rs.getInt("stock")));
        }, shopId);

        var categories = new LinkedHashMap<String, Category>();
        jdbc.query("SELECT id, name FROM yshop_store_product_category WHERE shop_id=? AND status=0 AND deleted=b'0' ORDER BY sort, id",
                rs -> {
                    categories.put(rs.getString("id"), new Category(rs.getLong("id"), rs.getString("name"), new ArrayList<>()));
                }, shopId);
        jdbc.query("SELECT p.id, p.cate_id, p.store_name, p.image, p.price, p.stock, p.spec_type FROM yshop_store_product p WHERE "
                + ON_SALE + " ORDER BY p.id", rs -> {
            var category = categories.get(rs.getString("cate_id"));
            if (category == null) {
                return; // Nhóm đang ẩn, thực đơn của khách cũng không có món này
            }
            long id = rs.getLong("id");
            var own = new Variant("", vnd(rs.getBigDecimal("price")), rs.getInt("stock"));
            var item = item(id, rs.getString("store_name"), rs.getString("image"), rs.getInt("spec_type") == 0, own,
                    prices.getOrDefault(id, List.of()), groups.getOrDefault(id, List.of()));
            if (!item.variants().isEmpty()) {
                category.items().add(item);
            }
        }, shopId);
        return new Menu(shopId, "VND", categories.values().stream().filter(category -> !category.items().isEmpty()).toList());
    }

    /** Cùng cách chọn dòng giá với StoreTableQuoteService: món không có tùy chọn gửi SKU rỗng. */
    private static Item item(long id, String name, String image, boolean simple, Variant own, List<Variant> variants,
                             List<OptionGroup> groups) {
        boolean plain = variants.isEmpty() ? simple
                : variants.size() == 1 && (simple || DefaultOption.matches(variants.get(0).sku()));
        if (plain) {
            var variant = variants.isEmpty() ? own : new Variant("", variants.get(0).price(), variants.get(0).stock());
            return new Item(id, name, image, List.of(), variant.price() == null ? List.of() : List.of(variant));
        }
        return new Item(id, name, image, groups, variants.stream().filter(variant -> variant.price() != null).toList());
    }

    /** Giá không phải số đồng nguyên không bán được, giống như khi báo giá. */
    private static String vnd(BigDecimal price) {
        return price == null || price.stripTrailingZeros().scale() > 0 ? null : price.toBigInteger().toString();
    }

    public record Menu(Long shopId, String currency, List<Category> categories) {}

    public record Category(Long id, String name, List<Item> items) {}

    public record Item(Long id, String name, String image, List<OptionGroup> groups, List<Variant> variants) {}

    public record OptionGroup(String name, List<String> values) {}

    public record Variant(String sku, String price, int stock) {}
}
