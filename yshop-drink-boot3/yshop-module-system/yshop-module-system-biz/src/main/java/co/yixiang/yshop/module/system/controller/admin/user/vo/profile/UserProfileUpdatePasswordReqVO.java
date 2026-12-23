package co.yixiang.yshop.module.system.controller.admin.user.vo.profile;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import jakarta.validation.constraints.NotEmpty;

@Schema(description = "管理后台 - 用户个人中心更新密码 Request VO")
@Data
public class UserProfileUpdatePasswordReqVO {

    @Schema(description = "旧密码", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @NotEmpty(message = "Mật khẩu cũ không được để trống")
    @Length(min = 4, max = 16, message = "Mật khẩu phải có từ 4 đến 16 ký tự")
    private String oldPassword;

    @Schema(description = "新密码", requiredMode = Schema.RequiredMode.REQUIRED, example = "654321")
    @NotEmpty(message = "Mật khẩu mới không được để trống")
    @Length(min = 4, max = 16, message = "Mật khẩu phải có từ 4 đến 16 ký tự")
    private String newPassword;

}
