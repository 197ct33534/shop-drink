package co.yixiang.yshop.module.coupon.enums;
import co.yixiang.yshop.framework.common.exception.ErrorCode;

public interface ErrorCodeConstants {
    ErrorCode COUPON_NOT_EXISTS = new ErrorCode(1008018000, "Không tìm thấy phiếu giảm giá");
    ErrorCode COUPON_USER_NOT_EXISTS = new ErrorCode(1008018001, "Không tìm thấy phiếu giảm giá đã nhận");
    ErrorCode COUPON_RECEIVED = new ErrorCode(1008018001, "Bạn đã nhận phiếu giảm giá này");
    ErrorCode COUPON_RECEIVE_ZERO = new ErrorCode(1008018001, "Đã hết phiếu giảm giá");
}

