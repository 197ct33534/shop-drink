package co.yixiang.yshop.module.order.controller.app.order.param;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @ClassName ProductReplyParam
 * @Author hupeng <610796224@qq.com>
 * @Date 2023/6/20
 **/
@Getter
@Setter
public class AppProductReplyParam {

    @NotBlank(message = "Bạn chưa nhập đánh giá")
    @Size(min = 1, max = 200,message = "Vượt quá độ dài cho phép")
    @Schema(description = "商品评论内容", required = true)
    private String comment;

    @Schema(description = "商品评论图片地址", required = true)
    private String pics;

    @NotBlank(message = "Bạn hãy chấm điểm món")
    @Schema(description = "商品评分", required = true)
    private String productScore;

    @NotBlank(message = "Bạn hãy chấm điểm món")
    @Schema(description = "服务评分", required = true)
    private String serviceScore;

    @NotBlank(message = "Thông tin không hợp lệ")
    @Schema(description = "参数有误", required = true)
    private String unique;
}
