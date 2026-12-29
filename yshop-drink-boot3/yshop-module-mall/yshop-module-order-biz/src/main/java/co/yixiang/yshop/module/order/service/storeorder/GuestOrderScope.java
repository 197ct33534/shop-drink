package co.yixiang.yshop.module.order.service.storeorder;

/**
 * Điều kiện SQL nhận diện đơn không đăng nhập (uid=0), dùng chung cho danh sách, pha chế, tem, thu, hủy, Excel và tổng quan.
 * Đơn chưa phân loại (order_source trống) vẫn được nhận diện bằng bàn hoặc khóa giao hàng như trước.
 */
public final class GuestOrderScope {
    /** Mọi đơn quầy phục vụ: đơn có bàn (khách quét QR hoặc nhân viên nhập) và đơn nhân viên bán mang đi. */
    public static final String DESK =
            "(guest_table_id IS NOT NULL OR (order_source='COUNTER' AND service_mode='PICKUP'))";
    /** Chỉ đơn khách tự gọi bằng mã QR tại bàn. */
    public static final String QR = "(guest_table_id IS NOT NULL AND (order_source IS NULL OR order_source='QR'))";
    /** Đơn khách đặt giao. Không suy ra từ việc thiếu bàn, vì đơn mang đi cũng không có bàn. */
    public static final String DELIVERY = "(order_type='takeout' AND guest_delivery_request_key IS NOT NULL)";

    /** Nguồn đơn để đối chiếu tiền. Đơn cũ chưa phân loại được tính theo cách nhận diện trước đây. */
    static final String SOURCE = "COALESCE(order_source, IF(" + DELIVERY + ", 'WEB', 'QR'))";

    /** Bàn đang phục vụ: bàn gốc cho tới khi nhân viên chuyển đơn. Biên nhận của khách luôn dùng guest_table_label. */
    static final String SERVING_ID = "COALESCE(serving_table_id, guest_table_id)";
    static final String SERVING_LABEL = "COALESCE(serving_table_label, guest_table_label)";
    /** Lọc theo bàn đang phục vụ, nhận mã bàn hai lần. Viết tách hai vế để dùng được chỉ mục của từng cột. */
    static final String AT_TABLE = "(serving_table_id=? OR (serving_table_id IS NULL AND guest_table_id=?))";

    /** Số ly đã hoàn của dòng món {@code i} trong yshop_store_order_cart_info. */
    public static final String RETURNED_CUPS = "(SELECT COALESCE(SUM(returned.quantity),0) FROM yshop_store_order_refund_item returned"
            + " WHERE returned.order_id=i.oid AND returned.line_id=i.id)";

    private static final String PICKUP_LABEL = "Mang đi";

    private GuestOrderScope() {}

    /**
     * Hai cột {@code refund_method}, {@code refund_time} lấy từ sổ quầy, trống khi chưa hoàn. Gồm cả các lần hoàn từng món, khi đó
     * giờ là của lần cuối.
     */
    static String refund(String orderId) {
        return refund(orderId, "");
    }

    /** Như {@link #refund}, chỉ tính khoản hoàn khi hủy đơn. */
    static String cancelRefund(String orderId) {
        return refund(orderId, " AND refunds.event_key NOT LIKE '" + GuestDeskCancellation.RETURN_KEY + "%'");
    }

    private static String refund(String orderId, String filter) {
        String from = " FROM yshop_store_guest_cash_ledger refunds WHERE refunds.order_id=" + orderId + " AND refunds.event_type='REFUND'"
                + filter + ")";
        return "(SELECT IF(COUNT(DISTINCT refunds.method)>1, 'mixed', MAX(refunds.method))" + from + " AS refund_method,"
                + " (SELECT MAX(refunds.occurred_at)" + from + " AS refund_time";
    }

    /** Nơi nhận món hiển thị ở quầy và in lên tem. */
    static String placeLabel(String tableLabel, String serviceMode) {
        return "PICKUP".equals(serviceMode) ? PICKUP_LABEL : tableLabel;
    }
}
