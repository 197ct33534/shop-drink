package co.yixiang.yshop.module.system.framework.sms.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;

@ConfigurationProperties(prefix = "yshop.sms-code")
@Validated
@Data
public class SmsCodeProperties {

    /**
     * 过期时间
     */
    @NotNull(message = "Thời gian hết hạn không được để trống")
    private Duration expireTimes;
    /**
     * 短信发送频率
     */
    @NotNull(message = "Tần suất gửi SMS không được để trống")
    private Duration sendFrequency;
    /**
     * 每日发送最大数量
     */
    @NotNull(message = "Giới hạn gửi mỗi ngày không được để trống")
    private Integer sendMaximumQuantityPerDay;
    /**
     * 验证码最小值
     */
    @NotNull(message = "Giá trị nhỏ nhất của mã xác nhận không được để trống")
    private Integer beginCode;
    /**
     * 验证码最大值
     */
    @NotNull(message = "Giá trị lớn nhất của mã xác nhận không được để trống")
    private Integer endCode;

}
