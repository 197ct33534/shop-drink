package co.yixiang.yshop.module.product.enums.product;

/**
 * Nhóm giữ chỗ của món không có tùy chọn.
 *
 * Món lưu với "Tùy chọn món: không" vẫn có một nhóm quy cách và đúng một dòng SKU để giữ giá và tồn kho.
 * Tên nhóm và giá trị này chỉ nằm trong kho dữ liệu: API trả SKU rỗng và không có nhóm tùy chọn,
 * biên nhận, hàng chờ pha chế, tem và tệp Excel không in chúng.
 */
public final class DefaultOption {

    /** Tên nhóm ghi cho món lưu mới. */
    public static final String NAME = "Quy cách";
    /** Giá trị duy nhất của nhóm, cũng là SKU của dòng giá. */
    public static final String VALUE = "Mặc định";
    /** Giá trị của các món lưu trước khi Việt hóa. Chạy sql/loc-04-default-option-label.sql để đổi tên. */
    public static final String LEGACY_VALUE = "默认";

    /** Điều kiện SQL chọn dòng SKU của món không có tùy chọn, dùng kèm product_id. */
    public static final String SKU_MATCH =
            "(sku='' OR BINARY sku IN ('" + VALUE + "','" + LEGACY_VALUE + "'))";

    private DefaultOption() {}

    /** SKU hoặc danh sách giá trị của nhóm đúng là giá trị giữ chỗ. */
    public static boolean isValue(String value) {
        return VALUE.equals(value) || LEGACY_VALUE.equals(value);
    }

    /** SKU khách gửi cho món không có tùy chọn: để trống, hoặc giá trị giữ chỗ từ trang đã mở trước đó. */
    public static boolean matches(String sku) {
        return sku == null || sku.isEmpty() || isValue(sku);
    }
}
