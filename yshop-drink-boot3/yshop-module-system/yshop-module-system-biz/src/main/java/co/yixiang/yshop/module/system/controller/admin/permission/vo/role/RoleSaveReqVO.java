package co.yixiang.yshop.module.system.controller.admin.permission.vo.role;

import com.mzt.logapi.starter.annotation.DiffLogField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "管理后台 - 角色创建/更新 Request VO")
@Data
public class RoleSaveReqVO {

    @Schema(description = "角色编号", example = "1")
    private Long id;

    @Schema(description = "角色名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "管理员")
    @NotBlank(message = "Tên vai trò không được để trống")
    @Size(max = 30, message = "Tên vai trò tối đa 30 ký tự")
    @DiffLogField(name = "Tên vai trò")
    private String name;

    @NotBlank(message = "Mã vai trò không được để trống")
    @Size(max = 100, message = "Mã vai trò tối đa 100 ký tự")
    @Schema(description = "角色编码", requiredMode = Schema.RequiredMode.REQUIRED, example = "ADMIN")
    @DiffLogField(name = "Mã vai trò")
    private String code;

    @Schema(description = "显示顺序", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "Thứ tự hiển thị không được để trống")
    @DiffLogField(name = "Thứ tự hiển thị")
    private Integer sort;

    @Schema(description = "备注", example = "我是一个角色")
    @DiffLogField(name = "Ghi chú")
    private String remark;

}
