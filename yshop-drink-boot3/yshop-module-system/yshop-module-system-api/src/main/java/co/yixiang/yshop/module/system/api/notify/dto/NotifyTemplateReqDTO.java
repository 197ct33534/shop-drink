package co.yixiang.yshop.module.system.api.notify.dto;

import co.yixiang.yshop.framework.common.enums.CommonStatusEnum;
import co.yixiang.yshop.framework.common.validation.InEnum;
import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

@Data
public class NotifyTemplateReqDTO {

    @NotEmpty(message = "Tên mẫu không được để trống")
    private String name;

    @NotNull(message = "Mã mẫu không được để trống")
    private String code;

    @NotNull(message = "Loại mẫu không được để trống")
    private Integer type;

    @NotEmpty(message = "Tên người gửi không được để trống")
    private String nickname;

    @NotEmpty(message = "Nội dung mẫu không được để trống")
    private String content;

    @NotNull(message = "Trạng thái không được để trống")
    @InEnum(value = CommonStatusEnum.class, message = "Trạng thái phải là {value}")
    private Integer status;

    private String remark;

}
