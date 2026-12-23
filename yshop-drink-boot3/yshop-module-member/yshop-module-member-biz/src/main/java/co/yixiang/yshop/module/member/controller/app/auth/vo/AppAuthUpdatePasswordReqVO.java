package co.yixiang.yshop.module.member.controller.app.auth.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.Length;


// TODO yshop：code review 相关逻辑
@Schema(description = "用户 APP - 修改密码 Request VO")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppAuthUpdatePasswordReqVO {

    @Schema(description = "用户旧密码", required = true, example = "123456")
    @NotBlank(message = "Bạn chưa nhập mật khẩu cũ")
    @Length(min = 4, max = 16, message = "Mật khẩu phải có từ 4 đến 16 ký tự")
    private String oldPassword;

    @Schema(description = "新密码", required = true, example = "buzhidao")
    @NotEmpty(message = "Bạn chưa nhập mật khẩu mới")
    @Length(min = 4, max = 16, message = "Mật khẩu phải có từ 4 đến 16 ký tự")
    private String password;
}
