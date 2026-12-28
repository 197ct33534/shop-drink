package co.yixiang.yshop.module.order.service.storeorder;

/**
 * Phân bổ giảm giá của đơn cho từng lần thu, bằng số đồng nguyên. Màn hình dùng cùng quy tắc trong {@code split.mjs}.
 * Giảm giá tính lũy kế trên phần món đã trả: lần thu cuối nhận nốt phần làm tròn, nên tổng các lần thu luôn bằng tiền của đơn
 * dù tách theo thứ tự nào.
 */
final class SplitAllocation {
    private SplitAllocation() {}

    /**
     * Số tiền phải thu cho {@code items} đồng tiền món.
     *
     * @param discount giảm giá của cả đơn, không lớn hơn {@code gross}
     * @param gross    tiền món của cả đơn, trước giảm giá
     * @param before   tiền món của các phần đã trả trước đó
     */
    static long due(long discount, long gross, long before, long items) {
        if (discount < 0 || discount > gross || before < 0 || items < 0 || before + items > gross) {
            throw new IllegalArgumentException("Invalid split: " + discount + "/" + gross + ", " + before + "+" + items);
        }
        return items - (discountUpTo(discount, gross, before + items) - discountUpTo(discount, gross, before));
    }

    private static long discountUpTo(long discount, long gross, long items) {
        if (gross == 0) {
            return 0;
        }
        // Làm tròn nửa đồng lên. Tiền của một đơn dưới một tỷ đồng nên phép nhân không tràn.
        return (Math.multiplyExact(2 * discount, items) + gross) / (2 * gross);
    }
}
