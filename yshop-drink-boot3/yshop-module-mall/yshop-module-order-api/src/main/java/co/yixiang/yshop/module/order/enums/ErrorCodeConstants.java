package co.yixiang.yshop.module.order.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

public interface ErrorCodeConstants {
    // ========== 订单1008007000==========
    ErrorCode STORE_ORDER_NOT_EXISTS = new ErrorCode(1008007000, "Không tìm thấy đơn hàng");
    ErrorCode STORE_ORDER_CART_INFO_NOT_EXISTS = new ErrorCode(1008007001, "Không tìm thấy chi tiết món trong đơn");
    ErrorCode STORE_ORDER_STATUS_NOT_EXISTS = new ErrorCode(1008007002, "Không tìm thấy lịch sử thao tác đơn hàng");
    ErrorCode STORE_AFTER_SALES_NOT_EXISTS = new ErrorCode(1008007003, "Không tìm thấy yêu cầu hậu mãi");
    ErrorCode STORE_AFTER_SALES_ITEM_NOT_EXISTS = new ErrorCode(1008007004, "Không tìm thấy chi tiết hậu mãi");
    ErrorCode STORE_AFTER_SALES_STATUS_NOT_EXISTS = new ErrorCode(1008007005, "Không tìm thấy lịch sử xử lý yêu cầu hậu mãi");
    ErrorCode INVALID_PRODUCT = new ErrorCode(1008007005, "Có món không còn bán, bạn vui lòng đặt lại");
    ErrorCode VALID_PRODUCT_EMPTY = new ErrorCode(1008007005, "Bạn chưa chọn món");
    ErrorCode PARAM_ERROR = new ErrorCode(1008007006, "Thông tin không hợp lệ");
    ErrorCode ORDER_EXPIRED = new ErrorCode(1008007007, "Đơn đã hết hạn, bạn vui lòng tải lại trang");
    ErrorCode SELECT_ADDRESS = new ErrorCode(1008007008, "Bạn hãy chọn địa chỉ nhận hàng");
    ErrorCode ORDER_GEN_FAIL = new ErrorCode(1008007009, "Không tạo được đơn hàng");
    ErrorCode ORDER_PAY_FINISH = new ErrorCode(1008007010, "Đơn đã thanh toán");
    ErrorCode PAY_YUE_NOT = new ErrorCode(1008007011, "Số dư không đủ");
    ErrorCode ORDER_STATUS_ERROR = new ErrorCode(1008007012, "Trạng thái đơn không hợp lệ");
    ErrorCode ORDER_STATUS_FINISH = new ErrorCode(1008007023, "Đơn đã hoàn tất, bạn không cần thao tác lại");
    ErrorCode COMMENT_PRODUCT_NOT_EXISTS = new ErrorCode(1008007013, "Không tìm thấy món cần đánh giá");
    ErrorCode COMMENT_PRODUCT_IN_EXISTS = new ErrorCode(1008007014, "Bạn đã đánh giá món này");
    ErrorCode ORDER_NOT_DELETE = new ErrorCode(1008007018, "Không thể xóa đơn này");
    ErrorCode ORDER_STATUS_NOT_EXPRESS_ = new ErrorCode(1008007015, "Chưa thể thêm thông tin giao hàng ở trạng thái này");
    ErrorCode ORDER_REFUND_NOT = new ErrorCode(1008007017, "Đơn chưa đủ điều kiện yêu cầu hậu mãi");
    ErrorCode ORDER_NOT_REVOKE = new ErrorCode(1008007016, "Không thể thu hồi đơn");
    ErrorCode ORDER_NOT_CANCEL = new ErrorCode(1008007018, "Không thể hủy đơn");
    ErrorCode ORDER_ADDRESS_REQUERED = new ErrorCode(1008007019, "Bạn hãy nhập thông tin người nhận của quán");
    ErrorCode ORDER_REFUNDING = new ErrorCode(1008007020, "Đang xử lý yêu cầu hoàn tiền");
    ErrorCode ORDER_REFUNDED = new ErrorCode(1008007021, "Đơn đã hoàn tiền");
    ErrorCode ORDER_PRICE_ERROR = new ErrorCode(1008007022, "Số tiền hoàn không hợp lệ");
    // ========== 订单电子面单记录 ==========
    ErrorCode STORE_ORDER_ELECTRONICS_NOT_EXISTS = new ErrorCode(1008010000, "Không tìm thấy vận đơn điện tử của đơn hàng");


    ErrorCode SHOP_CLOSED = new ErrorCode(1008007024, "Quán đang tạm ngưng nhận đơn");
    ErrorCode DELIVERY_MINIMUM = new ErrorCode(1008007025, "Giá trị món chưa đạt mức tối thiểu để giao hàng");
    ErrorCode DELIVERY_UNAVAILABLE = new ErrorCode(1008007026, "Quán này chưa nhận giao hàng");
    ErrorCode DELIVERY_OUT_OF_RANGE = new ErrorCode(1008007027, "Địa chỉ nằm ngoài phạm vi giao hàng của quán");
    ErrorCode STORE_ORDER_DESK_NOT = new ErrorCode(1008007023, "Không tìm thấy bàn này");



}
