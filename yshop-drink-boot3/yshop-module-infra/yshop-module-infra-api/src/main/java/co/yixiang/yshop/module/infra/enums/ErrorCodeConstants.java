package co.yixiang.yshop.module.infra.enums;

import co.yixiang.yshop.framework.common.exception.ErrorCode;

/**
 * Infra 错误码枚举类
 *
 * infra 系统，使用 1-001-000-000 段
 */
public interface ErrorCodeConstants {

    // ========== 参数配置 1-001-000-000 ==========
    ErrorCode CONFIG_NOT_EXISTS = new ErrorCode(1_001_000_001, "Không tìm thấy cấu hình tham số");
    ErrorCode CONFIG_KEY_DUPLICATE = new ErrorCode(1_001_000_002, "Khóa cấu hình đã tồn tại");
    ErrorCode CONFIG_CAN_NOT_DELETE_SYSTEM_TYPE = new ErrorCode(1_001_000_003, "Không thể xóa tham số mặc định của hệ thống");
    ErrorCode CONFIG_GET_VALUE_ERROR_IF_VISIBLE = new ErrorCode(1_001_000_004, "Không được phép xem cấu hình ẩn");

    // ========== 定时任务 1-001-001-000 ==========
    ErrorCode JOB_NOT_EXISTS = new ErrorCode(1_001_001_000, "Không tìm thấy tác vụ định kỳ");
    ErrorCode JOB_HANDLER_EXISTS = new ErrorCode(1_001_001_001, "Bộ xử lý tác vụ đã tồn tại");
    ErrorCode JOB_CHANGE_STATUS_INVALID = new ErrorCode(1_001_001_002, "Chỉ có thể bật hoặc tắt tác vụ");
    ErrorCode JOB_CHANGE_STATUS_EQUALS = new ErrorCode(1_001_001_003, "Tác vụ đã ở trạng thái này");
    ErrorCode JOB_UPDATE_ONLY_NORMAL_STATUS = new ErrorCode(1_001_001_004, "Bạn cần bật tác vụ trước khi sửa");
    ErrorCode JOB_CRON_EXPRESSION_VALID = new ErrorCode(1_001_001_005, "Biểu thức CRON không hợp lệ");
    ErrorCode JOB_HANDLER_BEAN_NOT_EXISTS = new ErrorCode(1_001_001_006, "Không tìm thấy Bean xử lý tác vụ");
    ErrorCode JOB_HANDLER_BEAN_TYPE_ERROR = new ErrorCode(1_001_001_007, "Bean xử lý tác vụ chưa triển khai giao diện JobHandler");

    // ========== API 错误日志 1-001-002-000 ==========
    ErrorCode API_ERROR_LOG_NOT_FOUND = new ErrorCode(1_001_002_000, "Không tìm thấy nhật ký lỗi API");
    ErrorCode API_ERROR_LOG_PROCESSED = new ErrorCode(1_001_002_001, "Lỗi API đã được xử lý");

    // ========= 文件相关 1-001-003-000 =================
    ErrorCode FILE_PATH_EXISTS = new ErrorCode(1_001_003_000, "Đường dẫn tệp đã tồn tại");
    ErrorCode FILE_NOT_EXISTS = new ErrorCode(1_001_003_001, "Không tìm thấy tệp");
    ErrorCode FILE_IS_EMPTY = new ErrorCode(1_001_003_002, "Tệp trống");

    // ========== 代码生成器 1-001-004-000 ==========
    ErrorCode CODEGEN_TABLE_EXISTS = new ErrorCode(1_001_004_002, "Định nghĩa bảng đã tồn tại");
    ErrorCode CODEGEN_IMPORT_TABLE_NULL = new ErrorCode(1_001_004_001, "Không tìm thấy bảng cần nhập");
    ErrorCode CODEGEN_IMPORT_COLUMNS_NULL = new ErrorCode(1_001_004_002, "Không tìm thấy trường cần nhập");
    ErrorCode CODEGEN_TABLE_NOT_EXISTS = new ErrorCode(1_001_004_004, "Không tìm thấy định nghĩa bảng");
    ErrorCode CODEGEN_COLUMN_NOT_EXISTS = new ErrorCode(1_001_004_005, "Không tìm thấy định nghĩa trường");
    ErrorCode CODEGEN_SYNC_COLUMNS_NULL = new ErrorCode(1_001_004_006, "Không tìm thấy trường cần đồng bộ");
    ErrorCode CODEGEN_SYNC_NONE_CHANGE = new ErrorCode(1_001_004_007, "Không có thay đổi để đồng bộ");
    ErrorCode CODEGEN_TABLE_INFO_TABLE_COMMENT_IS_NULL = new ErrorCode(1_001_004_008, "Thiếu chú thích bảng trong cơ sở dữ liệu");
    ErrorCode CODEGEN_TABLE_INFO_COLUMN_COMMENT_IS_NULL = new ErrorCode(1_001_004_009, "Thiếu chú thích cho trường ({}) trong cơ sở dữ liệu");
    ErrorCode CODEGEN_MASTER_TABLE_NOT_EXISTS = new ErrorCode(1_001_004_010, "Không tìm thấy định nghĩa bảng chính (id={})");
    ErrorCode CODEGEN_SUB_COLUMN_NOT_EXISTS = new ErrorCode(1_001_004_011, "Không tìm thấy trường (id={}) của bảng con");
    ErrorCode CODEGEN_MASTER_GENERATION_FAIL_NO_SUB_TABLE = new ErrorCode(1_001_004_012, "Không thể sinh mã cho bảng chính vì chưa có bảng con");

    // ========== 文件配置 1-001-006-000 ==========
    ErrorCode FILE_CONFIG_NOT_EXISTS = new ErrorCode(1_001_006_000, "Không tìm thấy cấu hình tệp");
    ErrorCode FILE_CONFIG_DELETE_FAIL_MASTER = new ErrorCode(1_001_006_001, "Không thể xóa cấu hình chính vì sẽ không tải tệp lên được");

    // ========== 数据源配置 1-001-007-000 ==========
    ErrorCode DATA_SOURCE_CONFIG_NOT_EXISTS = new ErrorCode(1_001_007_000, "Không tìm thấy cấu hình nguồn dữ liệu");
    ErrorCode DATA_SOURCE_CONFIG_NOT_OK = new ErrorCode(1_001_007_001, "Không thể kết nối do cấu hình nguồn dữ liệu không hợp lệ");

    // ========== 学生 1-001-201-000 ==========
    ErrorCode DEMO01_CONTACT_NOT_EXISTS = new ErrorCode(1_001_201_000, "Không tìm thấy liên hệ mẫu");
    ErrorCode DEMO02_CATEGORY_NOT_EXISTS = new ErrorCode(1_001_201_001, "Không tìm thấy danh mục mẫu");
    ErrorCode DEMO02_CATEGORY_EXITS_CHILDREN = new ErrorCode(1_001_201_002, "Không thể xóa khi còn danh mục mẫu con");
    ErrorCode DEMO02_CATEGORY_PARENT_NOT_EXITS = new ErrorCode(1_001_201_003,"Không tìm thấy danh mục mẫu cha");
    ErrorCode DEMO02_CATEGORY_PARENT_ERROR = new ErrorCode(1_001_201_004, "Danh mục mẫu không thể làm cấp trên của chính nó");
    ErrorCode DEMO02_CATEGORY_NAME_DUPLICATE = new ErrorCode(1_001_201_005, "Tên danh mục mẫu đã tồn tại");
    ErrorCode DEMO02_CATEGORY_PARENT_IS_CHILD = new ErrorCode(1_001_201_006, "Không thể chọn danh mục mẫu con làm danh mục cha");
    ErrorCode DEMO03_STUDENT_NOT_EXISTS = new ErrorCode(1_001_201_007, "Không tìm thấy học sinh");
    ErrorCode DEMO03_GRADE_NOT_EXISTS = new ErrorCode(1_001_201_008, "Không tìm thấy lớp học");
    ErrorCode DEMO03_GRADE_EXISTS = new ErrorCode(1_001_201_009, "Lớp học đã tồn tại");

}
