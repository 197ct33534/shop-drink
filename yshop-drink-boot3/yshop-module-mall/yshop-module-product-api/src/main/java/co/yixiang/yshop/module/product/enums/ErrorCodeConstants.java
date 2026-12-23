package co.yixiang.yshop.module.product.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

/**
 * Product 错误码枚举类
 *
 * product 系统，使用 1-008-000-000 段
 */
public interface ErrorCodeConstants {

    ErrorCode PARAM_ERROR = new ErrorCode(1008001000, "Thông tin không hợp lệ");
    // ========== 商品分类相关 1008001000 ============
    ErrorCode CATEGORY_NOT_EXISTS = new ErrorCode(1008001000, "Không tìm thấy danh mục món");
    ErrorCode CATEGORY_PARENT_NOT_EXISTS = new ErrorCode(1008001001, "Không tìm thấy danh mục cha");
    ErrorCode CATEGORY_PARENT_NOT_FIRST_LEVEL = new ErrorCode(1008001002, "Chỉ hỗ trợ tối đa 2 cấp danh mục");
    ErrorCode CATEGORY_EXISTS_CHILDREN = new ErrorCode(1008001003, "Không thể xóa vì vẫn còn danh mục con");
    ErrorCode CATEGORY_DISABLED = new ErrorCode(1008001004, "Danh mục món ({}) đã bị tắt, bạn không thể sử dụng");

    // ========== 商品品牌相关编号 1008002000 ==========
    ErrorCode BRAND_NOT_EXISTS = new ErrorCode(1008002000, "Không tìm thấy thương hiệu");
    ErrorCode BRAND_DISABLED = new ErrorCode(1008002001, "Không tìm thấy thương hiệu");
    ErrorCode BRAND_NAME_EXISTS = new ErrorCode(1008002002, "Tên thương hiệu đã tồn tại");

    // ========== 商品 1008003000 ==========
    ErrorCode STORE_PRODUCT_NOT_EXISTS = new ErrorCode(1008003000, "Không tìm thấy món");
    ErrorCode STORE_PRODUCT_ATTR_NOT_EXISTS = new ErrorCode(1008003001, "Không tìm thấy thuộc tính món");
    ErrorCode STORE_PRODUCT_ATTR_RESULT_NOT_EXISTS = new ErrorCode(1008003002, "Không tìm thấy chi tiết thuộc tính món");
    ErrorCode STORE_PRODUCT_ATTR_VALUE_NOT_EXISTS = new ErrorCode(1008003003, "Không tìm thấy giá trị thuộc tính món");
    ErrorCode STORE_PRODUCT_RULE_NOT_EXISTS = new ErrorCode(1008003004, "Không tìm thấy tùy chọn món");
    ErrorCode STORE_PRODUCT_RULE_NEED = new ErrorCode(1008003005, "Bạn hãy thêm ít nhất một giá trị tùy chọn");
    ErrorCode STORE_PRODUCT_RULE_RE = new ErrorCode(1008003006, "Bạn hãy nhập lại giá trị tùy chọn, bỏ dấu '-'");
    ErrorCode STORE_PRODUCT_STOCK_ERROR = new ErrorCode(1008003007, "Số lượng tồn kho phải từ 0 trở lên");
    ErrorCode STORE_PRODUCT_SLIDER_ERROR = new ErrorCode(1008003008, "Bạn hãy tải ảnh trình chiếu lên");
    ErrorCode STORE_PRODUCT_ATTR_NEED = new ErrorCode(1008003009, "Bạn hãy thiết lập ít nhất một thuộc tính");

    // ========== 运费模板 1008004000 ==========
    ErrorCode SHIPPING_TEMPLATES_NOT_EXISTS = new ErrorCode(1008004000, "Không tìm thấy mẫu phí giao hàng");
    ErrorCode SHIPPING_TEMPLATES_FREE_NOT_EXISTS = new ErrorCode(1008004001, "Bạn hãy thêm khu vực miễn phí giao hàng");
    ErrorCode SHIPPING_TEMPLATES_REGION_NOT_EXISTS = new ErrorCode(1008004002, "Bạn hãy thêm khu vực");
    ErrorCode SHIPPING_TEMPLATES_FREE_NEED = new ErrorCode(1008004000, "Bạn hãy chọn khu vực miễn phí giao hàng");


    // ========== 评论 1008005000 ==========
    ErrorCode STORE_PRODUCT_REPLY_NOT_EXISTS = new ErrorCode(1008005000, "Không tìm thấy đánh giá");
    ErrorCode STORE_PRODUCT_RELATION_NOT_EXISTS = new ErrorCode(1008005001, "Không tìm thấy lượt thích hoặc lưu món");
    ErrorCode STORE_PRODUCT_RELATION_EXISTS = new ErrorCode(1008005002, "Bạn đã lưu món này");
    ErrorCode PRODUCT_STOCK_LESS = new ErrorCode(1008005003, "Món không đủ hàng");


}
