package co.yixiang.yshop.module.member.controller.app.user.vo;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户信息 vo
 *
 * @author yshop
 */
@Data
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppUserNickVO {

    /**
     * 用户nickname
     */
    @NotBlank(message = "Bạn chưa nhập tên hiển thị")
    private String nickname;
    /**
     * 用户birthday
     */
    @NotBlank(message = "Bạn chưa nhập ngày sinh")
    private String birthday;
    /**
     * avatar
     */
    @NotBlank(message = "Bạn chưa chọn ảnh đại diện")
    private String avatar;
    /**
     * gender
     */
    private Integer gender;
    /**
     * mobile
     */
    private String mobile;




}
