package co.yixiang.yshop.module.shop.controller.admin.shopads.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import jakarta.validation.constraints.*;

/**
* 广告图管理 Base VO，提供给添加、修改、详细的子 VO 使用
* 如果子 VO 存在差异的字段，请不要添加到这里，影响 Swagger 文档生成
*/
@Data
public class ShopAdsBaseVO {

    @Schema(description = "图片")
    private String image;

    @Schema(description = "是否显现", required = true)
    @NotNull(message = "Bạn chưa chọn chế độ hiển thị")
    private Integer isSwitch;

    @Schema(description = "权重", required = true)
    @NotNull(message = "Bạn chưa nhập độ ưu tiên")
    private Integer weigh;

    @Schema(description = "所支持的店铺id用','区分，0代表全部", required = true, example = "2901")
    @NotNull(message = "Bạn hãy nhập mã quán, cách nhau bằng dấu phẩy (0 = tất cả)")
    private String shopId;

    private String shopName;

}
