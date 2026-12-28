package co.yixiang.yshop.module.store.config;

import java.util.HashSet;
import java.util.Set;

/** Danh sách chi nhánh trong một biến môi trường: để trống, các mã cách nhau bằng dấu phẩy, hoặc * (all) cho mọi chi nhánh. */
public record ShopIds(boolean every, Set<Long> ids) {

    public static ShopIds parse(String variable, String configured) {
        String value = configured == null ? "" : configured.trim();
        if (value.equals("*") || value.equalsIgnoreCase("all")) {
            return new ShopIds(true, Set.of());
        }
        Set<Long> ids = new HashSet<>();
        if (!value.isEmpty()) {
            for (String part : value.split(",", -1)) {
                String shopId = part.trim();
                if (!shopId.matches("[1-9]\\d{0,9}") || Long.parseLong(shopId) > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException(variable + " không hợp lệ: \"" + configured
                            + "\". Để trống, ghi * (hoặc all) cho mọi chi nhánh, hoặc ghi các mã chi nhánh"
                            + " là số nguyên dương cách nhau bằng dấu phẩy, ví dụ 91001,91002.");
                }
                ids.add(Long.valueOf(shopId));
            }
        }
        return new ShopIds(false, Set.copyOf(ids));
    }

    public boolean contains(long shopId) {
        return shopId > 0 && (every || ids.contains(shopId));
    }
}
