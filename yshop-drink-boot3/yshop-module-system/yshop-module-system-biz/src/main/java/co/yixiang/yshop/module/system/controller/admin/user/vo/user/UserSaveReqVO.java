package co.yixiang.yshop.module.system.controller.admin.user.vo.user;

import cn.hutool.core.util.ObjectUtil;
import co.yixiang.yshop.framework.common.validation.Mobile;
import co.yixiang.yshop.module.system.framework.operatelog.core.DeptParseFunction;
import co.yixiang.yshop.module.system.framework.operatelog.core.PostParseFunction;
import co.yixiang.yshop.module.system.framework.operatelog.core.SexParseFunction;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mzt.logapi.starter.annotation.DiffLogField;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import java.util.Set;

@Schema(description = "管理后台 - 用户创建/修改 Request VO")
@Data
public class UserSaveReqVO {

    @Schema(description = "用户编号", example = "1024")
    private Long id;

    @Schema(description = "用户账号", requiredMode = Schema.RequiredMode.REQUIRED, example = "yshop")
    @NotBlank(message = "Tên đăng nhập không được để trống")
    @Pattern(regexp = "^[a-zA-Z0-9]{4,30}$", message = "Tên đăng nhập chỉ được chứa chữ cái và chữ số")
    @Size(min = 4, max = 30, message = "Tên đăng nhập phải có từ 4 đến 30 ký tự")
    @DiffLogField(name = "Tên đăng nhập")
    private String username;

    @Schema(description = "用户昵称", requiredMode = Schema.RequiredMode.REQUIRED, example = "yshop")
    @Size(max = 30, message = "Tên hiển thị tối đa 30 ký tự")
    @DiffLogField(name = "Tên hiển thị")
    private String nickname;

    @Schema(description = "备注", example = "我是一个用户")
    @DiffLogField(name = "Ghi chú")
    private String remark;

    @Schema(description = "部门编号", example = "我是一个用户")
    @DiffLogField(name = "Bộ phận", function = DeptParseFunction.NAME)
    private Long deptId;

    @Schema(description = "岗位编号数组", example = "1")
    @DiffLogField(name = "Chức vụ", function = PostParseFunction.NAME)
    private Set<Long> postIds;

    @Schema(description = "用户邮箱", example = "yshop@yixiang.co")
    @Email(message = "Email không hợp lệ")
    @Size(max = 50, message = "Email tối đa 50 ký tự")
    @DiffLogField(name = "Email")
    private String email;

    @Schema(description = "手机号码", example = "15601691300")
    @Mobile
    @DiffLogField(name = "Số điện thoại")
    private String mobile;

    @Schema(description = "用户性别，参见 SexEnum 枚举类", example = "1")
    @DiffLogField(name = "Giới tính", function = SexParseFunction.NAME)
    private Integer sex;

    @Schema(description = "用户头像", example = "https://www.yixiang.co/xxx.png")
    @DiffLogField(name = "Ảnh đại diện")
    private String avatar;

    // ========== 仅【创建】时，需要传递的字段 ==========

    @Schema(description = "密码", requiredMode = Schema.RequiredMode.REQUIRED, example = "123456")
    @Length(min = 4, max = 16, message = "Mật khẩu phải có từ 4 đến 16 ký tự")
    private String password;

    @AssertTrue(message = "Mật khẩu không được để trống")
    @JsonIgnore
    public boolean isPasswordValid() {
        return id != null // 修改时，不需要传递
                || (ObjectUtil.isAllNotEmpty(password)); // 新增时，必须都传递 password
    }

}
