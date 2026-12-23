package co.yixiang.yshop.module.score.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
public interface ErrorCodeConstants {
    ErrorCode ORDER_NOT_EXISTS = new ErrorCode(1008018000, "Không tìm thấy đơn đổi điểm");
    ErrorCode PRODUCT_NOT_EXISTS = new ErrorCode(1008018001, "Không tìm thấy quà đổi điểm");
    ErrorCode SCORE_NOT = new ErrorCode(1008018002, "Bạn không đủ điểm");
    ErrorCode ORDER_PARAM_ERROR = new ErrorCode(1008018003, "Số lượng đổi quà không hợp lệ");
    ErrorCode ORDER_NOT_DELIVERED = new ErrorCode(1008018004, "Quà chưa được gửi đi");
    ErrorCode PRODUCT_NOT_STOCK = new ErrorCode(1008018002, "Không đủ hàng trong kho");
}

