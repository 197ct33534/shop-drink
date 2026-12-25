package co.yixiang.yshop.module.system.enums;

/**
 * System 操作日志枚举
 * 目的：统一管理，也减少 Service 里各种“复杂”字符串
 *
 * @author yshop
 */
public interface LogRecordConstants {

    // ======================= SYSTEM_USER 用户 =======================

    String SYSTEM_USER_TYPE = "Tài khoản nhân viên";
    String SYSTEM_USER_CREATE_SUB_TYPE = "Tạo tài khoản";
    String SYSTEM_USER_CREATE_SUCCESS = "Đã tạo tài khoản “{{#user.nickname}}”";
    String SYSTEM_USER_UPDATE_SUB_TYPE = "Sửa tài khoản";
    String SYSTEM_USER_UPDATE_SUCCESS = "Đã sửa tài khoản “{{#user.nickname}}”: {_DIFF{#updateReqVO}}";
    String SYSTEM_USER_DELETE_SUB_TYPE = "Xóa tài khoản";
    String SYSTEM_USER_DELETE_SUCCESS = "Đã xóa tài khoản “{{#user.nickname}}”";
    String SYSTEM_USER_UPDATE_PASSWORD_SUB_TYPE = "Đặt lại mật khẩu";
    // Không ghi mật khẩu vào nhật ký, kể cả dạng đã mã hóa
    String SYSTEM_USER_UPDATE_PASSWORD_SUCCESS = "Đã đặt lại mật khẩu của tài khoản “{{#user.nickname}}”";

    // ======================= SYSTEM_ROLE 角色 =======================

    String SYSTEM_ROLE_TYPE = "Vai trò";
    String SYSTEM_ROLE_CREATE_SUB_TYPE = "Tạo vai trò";
    String SYSTEM_ROLE_CREATE_SUCCESS = "Đã tạo vai trò “{{#role.name}}”";
    String SYSTEM_ROLE_UPDATE_SUB_TYPE = "Sửa vai trò";
    String SYSTEM_ROLE_UPDATE_SUCCESS = "Đã sửa vai trò “{{#role.name}}”: {_DIFF{#updateReqVO}}";
    String SYSTEM_ROLE_DELETE_SUB_TYPE = "Xóa vai trò";
    String SYSTEM_ROLE_DELETE_SUCCESS = "Đã xóa vai trò “{{#role.name}}”";

}
