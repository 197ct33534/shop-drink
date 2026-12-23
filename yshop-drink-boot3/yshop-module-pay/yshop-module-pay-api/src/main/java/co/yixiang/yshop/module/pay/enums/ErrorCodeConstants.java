package co.yixiang.yshop.module.pay.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

public interface ErrorCodeConstants {
    ErrorCode MERCHANT_DETAILS_NOT_EXISTS = new ErrorCode(1008009000, "Không tìm thấy cấu hình nhà cung cấp dịch vụ thanh toán");
}

