package co.yixiang.yshop.module.system.api.social.dto;

import co.yixiang.yshop.framework.common.enums.UserTypeEnum;
import co.yixiang.yshop.framework.common.validation.InEnum;
import co.yixiang.yshop.module.system.enums.social.SocialTypeEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 取消绑定社交用户 Request DTO
 *
 * @author yshop
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SocialUserBindReqDTO {

    /**
     * 用户编号
     */
    @NotNull(message = "Mã người dùng không được để trống")
    private Long userId;
    /**
     * 用户类型
     */
    @InEnum(UserTypeEnum.class)
    @NotNull(message = "Loại người dùng không được để trống")
    private Integer userType;

    /**
     * 社交平台的类型
     */
    @InEnum(SocialTypeEnum.class)
    @NotNull(message = "Loại mạng xã hội không được để trống")
    private Integer socialType;
    /**
     * 授权码
     */
    @NotEmpty(message = "Mã ủy quyền không được để trống")
    private String code;
    /**
     * state
     */
    @NotNull(message = "state không được để trống")
    private String state;

}
