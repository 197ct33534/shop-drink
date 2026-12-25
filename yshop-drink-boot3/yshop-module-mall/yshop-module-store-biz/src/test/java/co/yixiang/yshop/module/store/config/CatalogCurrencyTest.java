package co.yixiang.yshop.module.store.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogCurrencyTest {

    @Test
    void sellsInVndNowhereUnlessConfigured() {
        for (String value : new String[]{"", "   ", null}) {
            var currency = new CatalogCurrency(value);
            assertNull(currency.forShop(91001));
            assertNull(currency.forShop(null));
        }
    }

    @Test
    void sellsInVndOnlyInTheListedShops() {
        var currency = new CatalogCurrency(" 91001, 91002 ,91001");
        assertEquals("VND", currency.forShop(91001));
        assertEquals("VND", currency.forShop(91002));
        assertNull(currency.forShop(91003));
        assertNull(currency.forShop(0));
        assertNull(currency.forShop(null));
    }

    @Test
    void sellsInVndInEveryShopWhenAskedTo() {
        for (String value : new String[]{"*", " * ", "all", "ALL", " All "}) {
            var currency = new CatalogCurrency(value);
            assertEquals("VND", currency.forShop(1));
            assertEquals("VND", currency.forShop(91001));
            assertNull(currency.forShop(0));
            assertNull(currency.forShop(-1));
            assertNull(currency.forShop(null));
        }
    }

    @Test
    void refusesToStartOnAValueItCannotRead() {
        for (String value : new String[]{"91001,", ",91001", "91001,,91002", "91001;91002", "91001 91002", "abc",
                "*,91001", "all,91001", "**", "0", "-5", "91001,0", "1.5", "99999999999", "2147483648", "true"}) {
            var error = assertThrows(IllegalArgumentException.class, () -> new CatalogCurrency(value), value);
            assertTrue(error.getMessage().contains("VND_PILOT_SHOP_IDS"), error.getMessage());
            assertTrue(error.getMessage().contains("\"" + value + "\""), error.getMessage());
        }
    }
}
