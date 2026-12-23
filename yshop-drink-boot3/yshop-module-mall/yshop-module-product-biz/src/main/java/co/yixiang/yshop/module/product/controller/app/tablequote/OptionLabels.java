package co.yixiang.yshop.module.product.controller.app.tablequote;

import co.yixiang.yshop.module.product.dal.dataobject.storeproductattr.StoreProductAttrDO;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** Adds the attribute name to values that mean nothing alone, so "50%" becomes "50% đường". */
final class OptionLabels {
    private OptionLabels() {}

    static boolean needsName(String value) {
        return value.strip().matches("\\d+([.,]\\d+)?\\s*%?");
    }

    static List<String> of(List<String> values, List<StoreProductAttrDO> attributes) {
        var labels = new ArrayList<>(values);
        var unused = new ArrayList<>(attributes);
        var pending = new ArrayList<>(IntStream.range(0, values.size())
                .filter(index -> needsName(values.get(index))).boxed().toList());
        boolean progress = true;
        while (progress) {
            progress = false;
            for (var index : List.copyOf(pending)) {
                String value = values.get(index);
                var owners = unused.stream().filter(attribute -> offers(attribute, value)).toList();
                // Equal values, such as 50% sugar and 50% ice, can be named in either order.
                long same = pending.stream().filter(other -> values.get(other).equals(value)).count();
                if (owners.isEmpty() || owners.size() != same) {
                    continue;
                }
                var owner = owners.get(0);
                labels.set(index, value.strip() + " " + owner.getAttrName().strip().toLowerCase(Locale.ROOT));
                unused.remove(owner);
                pending.remove(index);
                progress = true;
            }
        }
        return List.copyOf(labels);
    }

    private static boolean offers(StoreProductAttrDO attribute, String value) {
        return attribute.getAttrName() != null && !attribute.getAttrName().isBlank() && attribute.getAttrValues() != null
                && Arrays.asList(attribute.getAttrValues().split(",", -1)).contains(value);
    }
}
