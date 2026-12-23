package co.yixiang.yshop.module.product.controller.app.tablequote;

import co.yixiang.yshop.module.product.dal.dataobject.storeproductattr.StoreProductAttrDO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OptionLabelsTest {
    private static final StoreProductAttrDO SUGAR = attribute("Đường", "100%,70%,50%,30%,0%");
    private static final StoreProductAttrDO SIZE = attribute("Size", "M,L");

    @Test
    void namesOnlyTheValuesThatNeedIt() {
        assertEquals(List.of("50% đường", "Ít đá", "M", "Trân châu"),
                OptionLabels.of(List.of("50%", "Ít đá", "M", "Trân châu"), List.of(SIZE, SUGAR)));
    }

    @Test
    void namesTheSamePercentageOnceForEachAttribute() {
        assertEquals(List.of("50% đường", "50% đá"),
                OptionLabels.of(List.of("50%", "50%"), List.of(SUGAR, attribute("Đá", "100%,50%"))));
    }

    @Test
    void usesTheValueOnlyOneAttributeOffersToNameTheOther() {
        assertEquals(List.of("50% đá", "70% đường"),
                OptionLabels.of(List.of("50%", "70%"), List.of(SUGAR, attribute("Đá", "100%,50%"))));
    }

    @Test
    void keepsTheValueWhenTheNameIsUncertain() {
        assertEquals(List.of("50%", "70%"),
                OptionLabels.of(List.of("50%", "70%"), List.of(SUGAR, attribute("Đá", "70%,50%"))));
        assertEquals(List.of("25%"), OptionLabels.of(List.of("25%"), List.of(SUGAR)));
        assertEquals(List.of("50%"), OptionLabels.of(List.of("50%"), List.of()));
    }

    @Test
    void ordersSavedWithoutLabelsStillShowTheirOptions() {
        var old = new StoreTableQuoteService.QuoteLine(1L, "50%,M", 1, "Trà", "35000", "35000", null, null);
        assertEquals(List.of("50%", "M"), old.optionLabels());
    }

    private static StoreProductAttrDO attribute(String name, String values) {
        return StoreProductAttrDO.builder().attrName(name).attrValues(values).build();
    }
}
