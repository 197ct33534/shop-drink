package co.yixiang.yshop.module.member.controller.app.auth.vo;

import co.yixiang.yshop.framework.common.validation.InEnum;
import co.yixiang.yshop.framework.common.validation.Mobile;
import co.yixiang.yshop.module.system.enums.sms.SmsSceneEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;


// TODO yshop：code review 相关逻辑
@Schema(description = "用户 APP - 校验验证码 Request VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppAuthCheckCodeReqVO {

    @Schema(description = "手机号", example = "15601691234")
    @NotBlank(message = "Bạn chưa nhập số điện thoại")
    @Mobile
    private String mobile;

    @Schema(description = "手机验证码", required = true, example = "1024")
    @NotBlank(message = "Bạn chưa nhập mã xác thực SMS")
    @Length(min = 4, max = 6, message = "Mã xác thực SMS phải có từ 4 đến 6 chữ số")
    @Pattern(regexp = "^[0-9]+$", message = "Mã xác thực SMS chỉ được chứa chữ số")
    private String code;

    @Schema(description = "发送场景,对应 SmsSceneEnum 枚举", example = "1")
    @NotNull(message = "Bạn chưa chọn mục đích gửi mã")
    @InEnum(SmsSceneEnum.class)
    private Integer scene;

}
