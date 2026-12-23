package co.yixiang.yshop.module.member.controller.app.auth.vo;

import co.yixiang.yshop.framework.common.validation.Mobile;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;


// TODO yshop：code review 相关逻辑
@Schema(description = "用户 APP - 重置密码 Request VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppAuthResetPasswordReqVO {

    @Schema(description = "新密码", required = true, example = "buzhidao")
    @NotEmpty(message = "Bạn chưa nhập mật khẩu mới")
    @Length(min = 4, max = 16, message = "Mật khẩu phải có từ 4 đến 16 ký tự")
    private String password;

    @Schema(description = "手机验证码", required = true, example = "1024")
    @NotEmpty(message = "Bạn chưa nhập mã xác thực SMS")
    @Length(min = 4, max = 6, message = "Mã xác thực SMS phải có từ 4 đến 6 chữ số")
    @Pattern(regexp = "^[0-9]+$", message = "Mã xác thực SMS chỉ được chứa chữ số")
    private String code;

    @Schema(description = "手机号",required = true,example = "15878962356")
    @NotBlank(message = "Bạn chưa nhập số điện thoại")
    @Mobile
    private String mobile;

}
