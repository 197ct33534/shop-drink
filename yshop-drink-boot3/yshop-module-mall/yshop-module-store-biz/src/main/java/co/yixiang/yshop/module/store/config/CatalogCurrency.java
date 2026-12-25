package co.yixiang.yshop.module.store.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;

/** Currency of an explicitly configured, current catalog. It does not describe historical orders. */
@Component
public class CatalogCurrency {

    private final boolean everyShop;
    private final Set<Integer> vndShopIds;

    /**
     * VND_PILOT_SHOP_IDS: để trống là chưa chi nhánh nào bán theo đồng, danh sách mã chi nhánh cách nhau bằng dấu phẩy,
     * hoặc * (all) khi toàn bộ bảng giá của hệ thống đã nhập theo đồng.
     */
    public CatalogCurrency(@Value("${VND_PILOT_SHOP_IDS:}") String configured) {
        String value = configured == null ? "" : configured.trim();
        this.everyShop = value.equals("*") || value.equalsIgnoreCase("all");
        Set<Integer> shopIds = new HashSet<>();
        if (!everyShop && !value.isEmpty()) {
            for (String part : value.split(",", -1)) {
                String shopId = part.trim();
                if (!shopId.matches("[1-9]\\d{0,9}") || Long.parseLong(shopId) > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("VND_PILOT_SHOP_IDS không hợp lệ: \"" + configured
                            + "\". Để trống, ghi * (hoặc all) cho mọi chi nhánh, hoặc ghi các mã chi nhánh"
                            + " là số nguyên dương cách nhau bằng dấu phẩy, ví dụ 91001,91002.");
                }
                shopIds.add(Integer.valueOf(shopId));
            }
        }
        this.vndShopIds = Set.copyOf(shopIds);
    }

    public String forShop(Integer shopId) {
        return shopId != null && shopId > 0 && (everyShop || vndShopIds.contains(shopId)) ? "VND" : null;
    }
}
