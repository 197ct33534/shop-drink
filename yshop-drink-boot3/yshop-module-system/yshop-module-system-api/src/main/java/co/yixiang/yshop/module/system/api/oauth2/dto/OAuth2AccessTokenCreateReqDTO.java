package co.yixiang.yshop.module.system.api.oauth2.dto;

import co.yixiang.yshop.framework.common.enums.UserTypeEnum;
import co.yixiang.yshop.framework.common.validation.InEnum;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * OAuth2.0 访问令牌创建 Request DTO
 *
 * @author yshop
 */
@Data
public class OAuth2AccessTokenCreateReqDTO implements Serializable {

    /**
     * 用户编号
     */
    @NotNull(message = "Mã người dùng không được để trống")
    private Long userId;
    /**
     * 用户类型
     */
    @NotNull(message = "Loại người dùng không được để trống")
    @InEnum(value = UserTypeEnum.class, message = "Loại người dùng phải là {value}")
    private Integer userType;
    /**
     * 客户端编号
     */
    @NotNull(message = "Mã ứng dụng khách không được để trống")
    private String clientId;
    /**
     * 授权范围
     */
    private List<String> scopes;

}
