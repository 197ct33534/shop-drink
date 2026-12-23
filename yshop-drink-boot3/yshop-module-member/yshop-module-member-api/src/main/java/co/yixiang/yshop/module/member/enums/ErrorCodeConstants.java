package co.yixiang.yshop.module.member.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

/**
 * Member 错误码枚举类
 *
 * member 系统，使用 1-004-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== 用户相关  1004001000============
    ErrorCode USER_NOT_EXISTS = new ErrorCode(1004001000, "Không tìm thấy người dùng");
    ErrorCode USER_PASSWORD_FAILED = new ErrorCode(1004001001, "Mật khẩu không đúng");

    // ========== AUTH 模块 1004003000 ==========
    ErrorCode AUTH_LOGIN_BAD_CREDENTIALS = new ErrorCode(1004003000, "Tài khoản hoặc mật khẩu không đúng");
    ErrorCode AUTH_LOGIN_USER_DISABLED = new ErrorCode(1004003001, "Tài khoản đã bị khóa");
    ErrorCode AUTH_TOKEN_EXPIRED = new ErrorCode(1004003004, "Phiên đăng nhập đã hết hạn");
    ErrorCode AUTH_THIRD_LOGIN_NOT_BIND = new ErrorCode(1004003005, "Bạn cần liên kết tài khoản");
    ErrorCode AUTH_WEIXIN_MINI_APP_PHONE_CODE_ERROR = new ErrorCode(1004003006, "Không lấy được số điện thoại");

    // ========== 用户收件地址 1004004000 ==========
    ErrorCode USER_ADDRESS_NOT_EXISTS = new ErrorCode(1004004000, "Không tìm thấy địa chỉ nhận hàng");
    ErrorCode USER_ADDRESS_PARAM_NOT_EXISTS = new ErrorCode(1004004001, "Địa chỉ nhận hàng không hợp lệ");
    ErrorCode USER_BILL_NOT_EXISTS = new ErrorCode(1004004001, "Không tìm thấy giao dịch của người dùng");
    ErrorCode MINI_AUTH_LOGIN_BAD = new ErrorCode(1004004002, "Đăng nhập thất bại, bạn hãy liên hệ quản trị viên");
    ErrorCode COUPON_NOT_CONDITION = new ErrorCode(1004004003, "Đơn chưa đủ điều kiện dùng phiếu giảm giá này");
    ErrorCode MINI_AUTH_LOGIN_BAD2 = new ErrorCode(1004004002, "Bạn hãy về trang chủ, tải lại trang rồi đăng nhập lại");

}
