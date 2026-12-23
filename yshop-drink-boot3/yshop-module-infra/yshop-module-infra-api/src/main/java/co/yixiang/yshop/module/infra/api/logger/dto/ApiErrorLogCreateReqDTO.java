package co.yixiang.yshop.module.infra.api.logger.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * API 错误日志
 *
 * @author yshop
 */
@Data
public class ApiErrorLogCreateReqDTO {

    /**
     * 链路编号
     */
    private String traceId;
    /**
     * 账号编号
     */
    private Long userId;
    /**
     * 用户类型
     */
    private Integer userType;
    /**
     * 应用名
     */
    @NotNull(message = "Tên ứng dụng không được để trống")
    private String applicationName;

    /**
     * 请求方法名
     */
    @NotNull(message = "Phương thức HTTP không được để trống")
    private String requestMethod;
    /**
     * 访问地址
     */
    @NotNull(message = "Địa chỉ truy cập không được để trống")
    private String requestUrl;
    /**
     * 请求参数
     */
    @NotNull(message = "Tham số yêu cầu không được để trống")
    private String requestParams;
    /**
     * 用户 IP
     */
    @NotNull(message = "Địa chỉ IP không được để trống")
    private String userIp;
    /**
     * 浏览器 UA
     */
    @NotNull(message = "User-Agent không được để trống")
    private String userAgent;

    /**
     * 异常时间
     */
    @NotNull(message = "Thời gian xảy ra lỗi không được để trống")
    private LocalDateTime exceptionTime;
    /**
     * 异常名
     */
    @NotNull(message = "Tên lỗi không được để trống")
    private String exceptionName;
    /**
     * 异常发生的类全名
     */
    @NotNull(message = "Tên đầy đủ của lớp phát sinh lỗi không được để trống")
    private String exceptionClassName;
    /**
     * 异常发生的类文件
     */
    @NotNull(message = "Tệp chứa lớp phát sinh lỗi không được để trống")
    private String exceptionFileName;
    /**
     * 异常发生的方法名
     */
    @NotNull(message = "Tên phương thức phát sinh lỗi không được để trống")
    private String exceptionMethodName;
    /**
     * 异常发生的方法所在行
     */
    @NotNull(message = "Số dòng phát sinh lỗi không được để trống")
    private Integer exceptionLineNumber;
    /**
     * 异常的栈轨迹异常的栈轨迹
     */
    @NotNull(message = "Dấu vết ngăn xếp không được để trống")
    private String exceptionStackTrace;
    /**
     * 异常导致的根消息
     */
    @NotNull(message = "Thông báo lỗi gốc không được để trống")
    private String exceptionRootCauseMessage;
    /**
     * 异常导致的消息
     */
    @NotNull(message = "Thông báo lỗi không được để trống")
    private String exceptionMessage;


}
