package co.yixiang.yshop.module.system.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

/**
 * System 错误码枚举类
 *
 * system 系统，使用 1-002-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== AUTH 模块 1-002-000-000 ==========
    ErrorCode AUTH_LOGIN_BAD_CREDENTIALS = new ErrorCode(1_002_000_000, "Sai tài khoản hoặc mật khẩu");
    ErrorCode AUTH_LOGIN_USER_DISABLED = new ErrorCode(1_002_000_001, "Tài khoản đã bị khóa");
    ErrorCode AUTH_LOGIN_CAPTCHA_CODE_ERROR = new ErrorCode(1_002_000_004, "Mã xác nhận không đúng hoặc đã hết hạn. Vui lòng thử lại.");
    ErrorCode AUTH_THIRD_LOGIN_NOT_BIND = new ErrorCode(1_002_000_005, "Bạn cần liên kết tài khoản");
    ErrorCode AUTH_TOKEN_EXPIRED = new ErrorCode(1_002_000_006, "Token đã hết hạn");
    ErrorCode AUTH_MOBILE_NOT_EXISTS = new ErrorCode(1_002_000_007, "Không tìm thấy số điện thoại");
    ErrorCode AUTH_STAFF_WITHOUT_SHOP = new ErrorCode(1_002_000_008, "Tài khoản chưa được gắn với chi nhánh nào. Vui lòng báo quản lý.");

    // ========== 菜单模块 1-002-001-000 ==========
    ErrorCode MENU_NAME_DUPLICATE = new ErrorCode(1_002_001_000, "Tên menu đã tồn tại");
    ErrorCode MENU_PARENT_NOT_EXISTS = new ErrorCode(1_002_001_001, "Không tìm thấy menu cha");
    ErrorCode MENU_PARENT_ERROR = new ErrorCode(1_002_001_002, "Menu không thể làm menu cha của chính nó");
    ErrorCode MENU_NOT_EXISTS = new ErrorCode(1_002_001_003, "Không tìm thấy menu");
    ErrorCode MENU_EXISTS_CHILDREN = new ErrorCode(1_002_001_004, "Không thể xóa khi còn menu con");
    ErrorCode MENU_PARENT_NOT_DIR_OR_MENU = new ErrorCode(1_002_001_005, "Menu cha phải là thư mục hoặc menu");

    // ========== 角色模块 1-002-002-000 ==========
    ErrorCode ROLE_NOT_EXISTS = new ErrorCode(1_002_002_000, "Không tìm thấy vai trò");
    ErrorCode ROLE_NAME_DUPLICATE = new ErrorCode(1_002_002_001, "Tên vai trò “{}” đã tồn tại");
    ErrorCode ROLE_CODE_DUPLICATE = new ErrorCode(1_002_002_002, "Mã vai trò “{}” đã tồn tại");
    ErrorCode ROLE_CAN_NOT_UPDATE_SYSTEM_TYPE_ROLE = new ErrorCode(1_002_002_003, "Không thể thay đổi vai trò mặc định của hệ thống");
    ErrorCode ROLE_IS_DISABLE = new ErrorCode(1_002_002_004, "Vai trò “{}” đã bị vô hiệu hóa");
    ErrorCode ROLE_ADMIN_CODE_ERROR = new ErrorCode(1_002_002_005, "Không thể dùng mã “{}”");

    // ========== 用户模块 1-002-003-000 ==========
    ErrorCode USER_USERNAME_EXISTS = new ErrorCode(1_002_003_000, "Tài khoản đã tồn tại");
    ErrorCode USER_MOBILE_EXISTS = new ErrorCode(1_002_003_001, "Số điện thoại đã được đăng ký");
    ErrorCode USER_EMAIL_EXISTS = new ErrorCode(1_002_003_002, "Email đã được đăng ký");
    ErrorCode USER_NOT_EXISTS = new ErrorCode(1_002_003_003, "Không tìm thấy người dùng");
    ErrorCode USER_IMPORT_LIST_IS_EMPTY = new ErrorCode(1_002_003_004, "Không có dữ liệu người dùng để nhập");
    ErrorCode USER_PASSWORD_FAILED = new ErrorCode(1_002_003_005, "Mật khẩu không đúng");
    ErrorCode USER_IS_DISABLE = new ErrorCode(1_002_003_006, "Tài khoản “{}” đã bị khóa");
    ErrorCode USER_COUNT_MAX = new ErrorCode(1_002_003_008, "Không thể tạo tài khoản vì quán đã đạt giới hạn {} tài khoản");

    // ========== 部门模块 1-002-004-000 ==========
    ErrorCode DEPT_NAME_DUPLICATE = new ErrorCode(1_002_004_000, "Tên bộ phận đã tồn tại");
    ErrorCode DEPT_PARENT_NOT_EXITS = new ErrorCode(1_002_004_001,"Không tìm thấy bộ phận cấp trên");
    ErrorCode DEPT_NOT_FOUND = new ErrorCode(1_002_004_002, "Không tìm thấy bộ phận");
    ErrorCode DEPT_EXITS_CHILDREN = new ErrorCode(1_002_004_003, "Không thể xóa khi còn bộ phận cấp dưới");
    ErrorCode DEPT_PARENT_ERROR = new ErrorCode(1_002_004_004, "Bộ phận không thể làm cấp trên của chính nó");
    ErrorCode DEPT_EXISTS_USER = new ErrorCode(1_002_004_005, "Không thể xóa bộ phận còn nhân viên");
    ErrorCode DEPT_NOT_ENABLE = new ErrorCode(1_002_004_006, "Không thể chọn bộ phận “{}” vì đã ngừng hoạt động");
    ErrorCode DEPT_PARENT_IS_CHILD = new ErrorCode(1_002_004_007, "Không thể chọn bộ phận cấp dưới làm cấp trên");

    // ========== 岗位模块 1-002-005-000 ==========
    ErrorCode POST_NOT_FOUND = new ErrorCode(1_002_005_000, "Không tìm thấy chức vụ");
    ErrorCode POST_NOT_ENABLE = new ErrorCode(1_002_005_001, "Không thể chọn chức vụ “{}” vì đã ngừng sử dụng");
    ErrorCode POST_NAME_DUPLICATE = new ErrorCode(1_002_005_002, "Tên chức vụ đã tồn tại");
    ErrorCode POST_CODE_DUPLICATE = new ErrorCode(1_002_005_003, "Mã chức vụ đã tồn tại");

    // ========== 字典类型 1-002-006-000 ==========
    ErrorCode DICT_TYPE_NOT_EXISTS = new ErrorCode(1_002_006_001, "Không tìm thấy loại từ điển");
    ErrorCode DICT_TYPE_NOT_ENABLE = new ErrorCode(1_002_006_002, "Không thể chọn loại từ điển đã ngừng sử dụng");
    ErrorCode DICT_TYPE_NAME_DUPLICATE = new ErrorCode(1_002_006_003, "Tên loại từ điển đã tồn tại");
    ErrorCode DICT_TYPE_TYPE_DUPLICATE = new ErrorCode(1_002_006_004, "Mã loại từ điển đã tồn tại");
    ErrorCode DICT_TYPE_HAS_CHILDREN = new ErrorCode(1_002_006_005, "Không thể xóa loại từ điển còn dữ liệu");

    // ========== 字典数据 1-002-007-000 ==========
    ErrorCode DICT_DATA_NOT_EXISTS = new ErrorCode(1_002_007_001, "Không tìm thấy giá trị từ điển");
    ErrorCode DICT_DATA_NOT_ENABLE = new ErrorCode(1_002_007_002, "Không thể chọn giá trị “{}” vì đã ngừng sử dụng");
    ErrorCode DICT_DATA_VALUE_DUPLICATE = new ErrorCode(1_002_007_003, "Giá trị từ điển đã tồn tại");

    // ========== 通知公告 1-002-008-000 ==========
    ErrorCode NOTICE_NOT_FOUND = new ErrorCode(1_002_008_001, "Không tìm thấy thông báo");

    // ========== 短信渠道 1-002-011-000 ==========
    ErrorCode SMS_CHANNEL_NOT_EXISTS = new ErrorCode(1_002_011_000, "Không tìm thấy kênh SMS");
    ErrorCode SMS_CHANNEL_DISABLE = new ErrorCode(1_002_011_001, "Không thể chọn kênh SMS đã tắt");
    ErrorCode SMS_CHANNEL_HAS_CHILDREN = new ErrorCode(1_002_011_002, "Không thể xóa kênh SMS còn mẫu tin nhắn");

    // ========== 短信模板 1-002-012-000 ==========
    ErrorCode SMS_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_012_000, "Không tìm thấy mẫu SMS");
    ErrorCode SMS_TEMPLATE_CODE_DUPLICATE = new ErrorCode(1_002_012_001, "Mã mẫu SMS “{}” đã tồn tại");
    ErrorCode SMS_TEMPLATE_API_ERROR = new ErrorCode(1_002_012_002, "Không thể gọi API mẫu SMS. Lý do: {}");
    ErrorCode SMS_TEMPLATE_API_AUDIT_CHECKING = new ErrorCode(1_002_012_003, "Mẫu SMS đang chờ duyệt");
    ErrorCode SMS_TEMPLATE_API_AUDIT_FAIL = new ErrorCode(1_002_012_004, "Mẫu SMS bị từ chối. Lý do: {}");
    ErrorCode SMS_TEMPLATE_API_NOT_FOUND = new ErrorCode(1_002_012_005, "Không tìm thấy mẫu SMS trên hệ thống của nhà cung cấp");

    // ========== 短信发送 1-002-013-000 ==========
    ErrorCode SMS_SEND_MOBILE_NOT_EXISTS = new ErrorCode(1_002_013_000, "Không tìm thấy số điện thoại");
    ErrorCode SMS_SEND_MOBILE_TEMPLATE_PARAM_MISS = new ErrorCode(1_002_013_001, "Thiếu tham số mẫu ({})");
    ErrorCode SMS_SEND_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_013_002, "Không tìm thấy mẫu SMS");

    // ========== 短信验证码 1-002-014-000 ==========
    ErrorCode SMS_CODE_NOT_FOUND = new ErrorCode(1_002_014_000, "Không tìm thấy mã xác nhận");
    ErrorCode SMS_CODE_EXPIRED = new ErrorCode(1_002_014_001, "Mã xác nhận đã hết hạn");
    ErrorCode SMS_CODE_USED = new ErrorCode(1_002_014_002, "Mã xác nhận đã được sử dụng");
    ErrorCode SMS_CODE_NOT_CORRECT = new ErrorCode(1_002_014_003, "Mã xác nhận không đúng");
    ErrorCode SMS_CODE_EXCEED_SEND_MAXIMUM_QUANTITY_PER_DAY = new ErrorCode(1_002_014_004, "Đã vượt giới hạn SMS trong ngày");
    ErrorCode SMS_CODE_SEND_TOO_FAST = new ErrorCode(1_002_014_005, "Bạn gửi SMS quá thường xuyên");
    ErrorCode SMS_CODE_IS_EXISTS = new ErrorCode(1_002_014_006, "Số điện thoại đã được sử dụng");
    ErrorCode SMS_CODE_IS_UNUSED = new ErrorCode(1_002_014_007, "Mã xác nhận chưa được sử dụng");

    // ========== 租户信息 1-002-015-000 ==========
    ErrorCode TENANT_NOT_EXISTS = new ErrorCode(1_002_015_000, "Không tìm thấy quán");
    ErrorCode TENANT_DISABLE = new ErrorCode(1_002_015_001, "Quán “{}” đã bị khóa");
    ErrorCode TENANT_EXPIRE = new ErrorCode(1_002_015_002, "Gói dịch vụ của quán “{}” đã hết hạn");
    ErrorCode TENANT_CAN_NOT_UPDATE_SYSTEM = new ErrorCode(1_002_015_003, "Không thể sửa hoặc xóa quán mặc định của hệ thống");
    ErrorCode TENANT_NAME_DUPLICATE = new ErrorCode(1_002_015_004, "Tên quán “{}” đã tồn tại");
    ErrorCode TENANT_WEBSITE_DUPLICATE = new ErrorCode(1_002_015_005, "Tên miền “{}” đã có quán sử dụng");

    // ========== 租户套餐 1-002-016-000 ==========
    ErrorCode TENANT_PACKAGE_NOT_EXISTS = new ErrorCode(1_002_016_000, "Không tìm thấy gói dịch vụ");
    ErrorCode TENANT_PACKAGE_USED = new ErrorCode(1_002_016_001, "Bạn cần chuyển các quán sang gói khác trước khi xóa gói này");
    ErrorCode TENANT_PACKAGE_DISABLE = new ErrorCode(1_002_016_002, "Gói dịch vụ “{}” đã ngừng hoạt động");

    // ========== 社交用户 1-002-018-000 ==========
    ErrorCode SOCIAL_USER_AUTH_FAILURE = new ErrorCode(1_002_018_000, "Ủy quyền qua mạng xã hội thất bại. Lý do: {}");
    ErrorCode SOCIAL_USER_NOT_FOUND = new ErrorCode(1_002_018_001, "Không tìm thấy người dùng để ủy quyền qua mạng xã hội");

    ErrorCode SOCIAL_CLIENT_WEIXIN_MINI_APP_PHONE_CODE_ERROR = new ErrorCode(1_002_018_200, "Không lấy được số điện thoại");
    ErrorCode SOCIAL_CLIENT_NOT_EXISTS = new ErrorCode(1_002_018_201, "Không tìm thấy ứng dụng mạng xã hội");
    ErrorCode SOCIAL_CLIENT_UNIQUE = new ErrorCode(1_002_018_202, "Ứng dụng mạng xã hội đã được cấu hình");

    // ========== OAuth2 客户端 1-002-020-000 =========
    ErrorCode OAUTH2_CLIENT_NOT_EXISTS = new ErrorCode(1_002_020_000, "Không tìm thấy ứng dụng OAuth2");
    ErrorCode OAUTH2_CLIENT_EXISTS = new ErrorCode(1_002_020_001, "Mã ứng dụng OAuth2 đã tồn tại");
    ErrorCode OAUTH2_CLIENT_DISABLE = new ErrorCode(1_002_020_002, "Ứng dụng OAuth2 đã bị vô hiệu hóa");
    ErrorCode OAUTH2_CLIENT_AUTHORIZED_GRANT_TYPE_NOT_EXISTS = new ErrorCode(1_002_020_003, "Loại ủy quyền chưa được hỗ trợ");
    ErrorCode OAUTH2_CLIENT_SCOPE_OVER = new ErrorCode(1_002_020_004, "Phạm vi ủy quyền vượt mức cho phép");
    ErrorCode OAUTH2_CLIENT_REDIRECT_URI_NOT_MATCH = new ErrorCode(1_002_020_005, "redirect_uri không hợp lệ: {}");
    ErrorCode OAUTH2_CLIENT_CLIENT_SECRET_ERROR = new ErrorCode(1_002_020_006, "client_secret không hợp lệ: {}");

    // ========== OAuth2 授权 1-002-021-000 =========
    ErrorCode OAUTH2_GRANT_CLIENT_ID_MISMATCH = new ErrorCode(1_002_021_000, "client_id không khớp");
    ErrorCode OAUTH2_GRANT_REDIRECT_URI_MISMATCH = new ErrorCode(1_002_021_001, "redirect_uri không khớp");
    ErrorCode OAUTH2_GRANT_STATE_MISMATCH = new ErrorCode(1_002_021_002, "state không khớp");
    ErrorCode OAUTH2_GRANT_CODE_NOT_EXISTS = new ErrorCode(1_002_021_003, "Không tìm thấy mã ủy quyền");

    // ========== OAuth2 授权 1-002-022-000 =========
    ErrorCode OAUTH2_CODE_NOT_EXISTS = new ErrorCode(1_002_022_000, "Không tìm thấy mã ủy quyền");
    ErrorCode OAUTH2_CODE_EXPIRE = new ErrorCode(1_002_022_001, "Mã ủy quyền đã hết hạn");

    // ========== 邮箱账号 1-002-023-000 ==========
    ErrorCode MAIL_ACCOUNT_NOT_EXISTS = new ErrorCode(1_002_023_000, "Không tìm thấy tài khoản email");
    ErrorCode MAIL_ACCOUNT_RELATE_TEMPLATE_EXISTS = new ErrorCode(1_002_023_001, "Không thể xóa tài khoản email còn mẫu thư");

    // ========== 邮件模版 1-002-024-000 ==========
    ErrorCode MAIL_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_024_000, "Không tìm thấy mẫu email");
    ErrorCode MAIL_TEMPLATE_CODE_EXISTS = new ErrorCode(1_002_024_001, "Mã mẫu email “{}” đã tồn tại");

    // ========== 邮件发送 1-002-025-000 ==========
    ErrorCode MAIL_SEND_TEMPLATE_PARAM_MISS = new ErrorCode(1_002_025_000, "Thiếu tham số mẫu ({})");
    ErrorCode MAIL_SEND_MAIL_NOT_EXISTS = new ErrorCode(1_002_025_001, "Không tìm thấy địa chỉ email");

    // ========== 站内信模版 1-002-026-000 ==========
    ErrorCode NOTIFY_TEMPLATE_NOT_EXISTS = new ErrorCode(1_002_026_000, "Không tìm thấy mẫu tin nhắn nội bộ");
    ErrorCode NOTIFY_TEMPLATE_CODE_DUPLICATE = new ErrorCode(1_002_026_001, "Mã mẫu tin nhắn nội bộ “{}” đã tồn tại");

    // ========== 站内信模版 1-002-027-000 ==========

    // ========== 站内信发送 1-002-028-000 ==========
    ErrorCode NOTIFY_SEND_TEMPLATE_PARAM_MISS = new ErrorCode(1_002_028_000, "Thiếu tham số mẫu ({})");

}
