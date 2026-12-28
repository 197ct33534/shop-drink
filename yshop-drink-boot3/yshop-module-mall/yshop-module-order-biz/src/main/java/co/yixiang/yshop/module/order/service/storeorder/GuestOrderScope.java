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

    private static final String PICKUP_LABEL = "Mang đi";

    private GuestOrderScope() {}

    /** Nơi nhận món hiển thị ở quầy và in lên tem. */
    static String placeLabel(String tableLabel, String serviceMode) {
        return "PICKUP".equals(serviceMode) ? PICKUP_LABEL : tableLabel;
    }
}
