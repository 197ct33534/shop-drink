package co.yixiang.yshop.module.store.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/** Currency of an explicitly configured, current catalog. It does not describe historical orders. */
@Component
public class CatalogCurrency {

    private final Set<Integer> vndShopIds;

    public CatalogCurrency(@Value("${VND_PILOT_SHOP_IDS:}") List<Integer> vndShopIds) {
        this.vndShopIds = Set.copyOf(vndShopIds);
    }

    public String forShop(Integer shopId) {
        return shopId != null && shopId > 0 && vndShopIds.contains(shopId) ? "VND" : null;
    }
}
