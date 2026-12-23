package co.yixiang.yshop.module.store.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

public interface ErrorCodeConstants {
    ErrorCode SHOP_NOT_EXISTS = new ErrorCode(1008016000, "Không tìm thấy quán");
    ErrorCode WEB_PRINT_NOT_EXISTS = new ErrorCode(1008016001, "Không tìm thấy máy in Yilianyun");
    ErrorCode STORE_REVENUE_NOT_EXISTS = new ErrorCode(1008016002, "Không tìm thấy chi tiết thu chi của quán");
    ErrorCode WITHDRAWAL_NOT_EXISTS = new ErrorCode(1008016003, "Không tìm thấy yêu cầu rút tiền");
    ErrorCode USER_BANK_NOT_EXISTS = new ErrorCode(1008016004, "Không tìm thấy tài khoản nhận tiền");
}
