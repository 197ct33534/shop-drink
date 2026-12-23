package co.yixiang.yshop.module.express.controller.admin.express.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import jakarta.validation.constraints.NotNull;

@Schema(description = "管理后台 - 快递公司更新 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class ExpressUpdateReqVO extends ExpressBaseVO {

    @Schema(description = "快递公司id", required = true, example = "27172")
    @NotNull(message = "Thiếu mã đơn vị vận chuyển")
    private Integer id;

}
