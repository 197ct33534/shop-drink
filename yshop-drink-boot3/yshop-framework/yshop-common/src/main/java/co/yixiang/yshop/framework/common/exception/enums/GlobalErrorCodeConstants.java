package co.yixiang.yshop.framework.common.exception.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

/**
 * 全局错误码枚举
 * 0-999 系统异常编码保留
 *
 * 一般情况下，使用 HTTP 响应状态码 https://developer.mozilla.org/zh-CN/docs/Web/HTTP/Status
 * 虽然说，HTTP 响应状态码作为业务使用表达能力偏弱，但是使用在系统层面还是非常不错的
 * 比较特殊的是，因为之前一直使用 0 作为成功，就不使用 200 啦。
 *
 * @author yshop
 */
public interface GlobalErrorCodeConstants {

    ErrorCode SUCCESS = new ErrorCode(0, "Thành công");

    // ========== 客户端错误段 ==========

    ErrorCode BAD_REQUEST = new ErrorCode(400, "Tham số không hợp lệ");
    ErrorCode UNAUTHORIZED = new ErrorCode(401, "Bạn chưa đăng nhập");
    ErrorCode FORBIDDEN = new ErrorCode(403, "Bạn không có quyền thực hiện thao tác này");
    ErrorCode NOT_FOUND = new ErrorCode(404, "Không tìm thấy yêu cầu");
    ErrorCode METHOD_NOT_ALLOWED = new ErrorCode(405, "Phương thức yêu cầu không hợp lệ");
    ErrorCode LOCKED = new ErrorCode(423, "Yêu cầu thất bại, bạn vui lòng thử lại sau"); // 并发请求，不允许
    ErrorCode TOO_MANY_REQUESTS = new ErrorCode(429, "Quá nhiều yêu cầu, bạn vui lòng thử lại sau");

    // ========== 服务端错误段 ==========

    ErrorCode INTERNAL_SERVER_ERROR = new ErrorCode(500, "Lỗi hệ thống");
    ErrorCode NOT_IMPLEMENTED = new ErrorCode(501, "Tính năng chưa có hoặc chưa bật");
    ErrorCode ERROR_CONFIGURATION = new ErrorCode(502, "Cấu hình không hợp lệ");

    // ========== 自定义错误段 ==========
    ErrorCode REPEATED_REQUESTS = new ErrorCode(900, "Yêu cầu bị trùng, bạn vui lòng thử lại sau"); // 重复请求
    ErrorCode DEMO_DENY = new ErrorCode(901, "Chế độ dùng thử không cho phép ghi dữ liệu");

    ErrorCode UNKNOWN = new ErrorCode(999, "Lỗi không xác định");

}
