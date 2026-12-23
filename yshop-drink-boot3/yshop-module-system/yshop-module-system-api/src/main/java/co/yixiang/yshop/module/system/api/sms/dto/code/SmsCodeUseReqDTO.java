package co.yixiang.yshop.module.system.api.sms.dto.code;

import co.yixiang.yshop.framework.common.validation.InEnum;
import co.yixiang.yshop.framework.common.validation.Mobile;
import co.yixiang.yshop.module.system.enums.sms.SmsSceneEnum;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 短信验证码的使用 Request DTO
 *
 * @author yshop
 */
@Data
public class SmsCodeUseReqDTO {

    /**
     * 手机号
     */
    @Mobile
    @NotEmpty(message = "Số điện thoại không được để trống")
    private String mobile;
    /**
     * 发送场景
     */
    @NotNull(message = "Mục đích gửi không được để trống")
    @InEnum(SmsSceneEnum.class)
    private Integer scene;
    /**
     * 验证码
     */
    @NotEmpty(message = "Thiếu mã xác nhận")
    private String code;
    /**
     * 使用 IP
     */
    @NotEmpty(message = "IP sử dụng mã không được để trống")
    private String usedIp;

}
