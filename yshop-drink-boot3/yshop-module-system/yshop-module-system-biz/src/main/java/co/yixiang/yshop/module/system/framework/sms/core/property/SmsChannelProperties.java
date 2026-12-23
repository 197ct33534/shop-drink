package co.yixiang.yshop.module.system.framework.sms.core.property;

import co.yixiang.yshop.module.system.framework.sms.core.enums.SmsChannelEnum;
import lombok.Data;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 短信渠道配置类
 *
 * @author zzf
 * @since 2021/1/25 17:01
 */
@Data
@Validated
public class SmsChannelProperties {

    /**
     * 渠道编号
     */
    @NotNull(message = "ID kênh SMS không được để trống")
    private Long id;
    /**
     * 短信签名
     */
    @NotEmpty(message = "Chữ ký SMS không được để trống")
    private String signature;
    /**
     * 渠道编码
     *
     * 枚举 {@link SmsChannelEnum}
     */
    @NotEmpty(message = "Mã kênh không được để trống")
    private String code;
    /**
     * 短信 API 的账号
     */
    @NotEmpty(message = "Tài khoản API SMS không được để trống")
    private String apiKey;
    /**
     * 短信 API 的密钥
     */
    @NotEmpty(message = "Khóa API SMS không được để trống")
    private String apiSecret;
    /**
     * 短信发送回调 URL
     */
    private String callbackUrl;

}
