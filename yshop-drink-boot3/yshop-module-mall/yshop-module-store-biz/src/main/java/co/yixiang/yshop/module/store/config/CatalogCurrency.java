package co.yixiang.yshop.module.store.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Currency of an explicitly configured, current catalog. It does not describe historical orders. */
@Component
public class CatalogCurrency {

    private final ShopIds vndShops;

    /**
     * VND_PILOT_SHOP_IDS: để trống là chưa chi nhánh nào bán theo đồng, danh sách mã chi nhánh cách nhau bằng dấu phẩy,
     * hoặc * (all) khi toàn bộ bảng giá của hệ thống đã nhập theo đồng.
     */
    public CatalogCurrency(@Value("${VND_PILOT_SHOP_IDS:}") String configured) {
        this.vndShops = ShopIds.parse("VND_PILOT_SHOP_IDS", configured);
    }

    public String forShop(Integer shopId) {
        return shopId != null && vndShops.contains(shopId) ? "VND" : null;
    }
}
