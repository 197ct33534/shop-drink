package co.yixiang.yshop.module.infra.api.logger.dto;

import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * API 访问日志
 *
 * @author yshop
 */
@Data
public class ApiAccessLogCreateReqDTO {

    /**
     * 链路追踪编号
     */
    private String traceId;
    /**
     * 用户编号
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
    private String requestParams;
    /**
     * 响应结果
     */
    private String responseBody;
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
     * 操作模块
     */
    private String operateModule;
    /**
     * 操作名
     */
    private String operateName;
    /**
     * 操作分类
     *
     * 枚举，参见 OperateTypeEnum 类
     */
    private Integer operateType;

    /**
     * 开始请求时间
     */
    @NotNull(message = "Thời gian bắt đầu yêu cầu không được để trống")
    private LocalDateTime beginTime;
    /**
     * 结束请求时间
     */
    @NotNull(message = "Thời gian kết thúc yêu cầu không được để trống")
    private LocalDateTime endTime;
    /**
     * 执行时长，单位：毫秒
     */
    @NotNull(message = "Thời gian thực thi không được để trống")
    private Integer duration;
    /**
     * 结果码
     */
    @NotNull(message = "Mã lỗi không được để trống")
    private Integer resultCode;
    /**
     * 结果提示
     */
    private String resultMsg;

}
