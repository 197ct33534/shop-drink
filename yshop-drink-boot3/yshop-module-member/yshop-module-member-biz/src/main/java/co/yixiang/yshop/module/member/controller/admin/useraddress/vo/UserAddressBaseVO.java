package co.yixiang.yshop.module.member.controller.admin.useraddress.vo;

import co.yixiang.yshop.framework.desensitize.core.slider.annotation.MobileDesensitize;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;


/**
* 用户地址 Base VO，提供给添加、修改、详细的子 VO 使用
* 如果子 VO 存在差异的字段，请不要添加到这里，影响 Swagger 文档生成
*/
@Data
public class UserAddressBaseVO {

    @Schema(description = "用户id", required = true, example = "25124")
    @NotNull(message = "Thiếu mã người dùng")
    private Long uid;

    @Schema(description = "收货人姓名", required = true, example = "李四")
    @NotNull(message = "Bạn chưa nhập tên người nhận")
    private String realName;

    @MobileDesensitize
    @Schema(description = "收货人电话", required = true)
    @NotNull(message = "Bạn chưa nhập số điện thoại người nhận")
    private String phone;

    @Schema(description = "收货人所在省", required = true)
    @NotNull(message = "Bạn chưa chọn tỉnh của người nhận")
    private String province;

    @Schema(description = "收货人所在市", required = true)
    @NotNull(message = "Bạn chưa chọn thành phố của người nhận")
    private String city;

    @Schema(description = "城市id", example = "15595")
    private Integer cityId;

    @Schema(description = "收货人所在区", required = true)
    @NotNull(message = "Bạn chưa chọn quận/huyện của người nhận")
    private String district;

    @Schema(description = "收货人详细地址", required = true)
    @NotNull(message = "Bạn chưa nhập địa chỉ chi tiết của người nhận")
    private String detail;

    @Schema(description = "邮编", required = true)
    @NotNull(message = "Bạn chưa nhập mã bưu chính")
    private String postCode;

    @Schema(description = "经度", required = true)
    @NotNull(message = "Thiếu kinh độ")
    private String longitude;

    @Schema(description = "纬度", required = true)
    @NotNull(message = "Thiếu vĩ độ")
    private String latitude;

    @Schema(description = "是否默认", required = true)
    @NotNull(message = "Bạn chưa chọn có đặt làm địa chỉ mặc định hay không")
    private Integer isDefault;

    private String address;

}
