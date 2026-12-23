package co.yixiang.yshop.module.coupon.controller.admin.couponuser.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDateTime;
import java.util.*;
import java.math.BigDecimal;
import java.math.BigDecimal;
import jakarta.validation.constraints.*;

/**
* 用户领的优惠券 Base VO，提供给添加、修改、详细的子 VO 使用
* 如果子 VO 存在差异的字段，请不要添加到这里，影响 Swagger 文档生成
*/
@Data
public class CouponUserBaseVO {

    @Schema(description = "店铺id,0表示通用", required = true, example = "32582")
    @NotNull(message = "Bạn chưa nhập mã quán (0 = tất cả)")
    private String shopId;

    @Schema(description = "店铺名称逗号隔开", example = "yshop")
    private String shopName;

    @Schema(description = "优惠券名称", required = true)
    @NotNull(message = "Bạn chưa nhập tên phiếu giảm giá")
    private String title;

    @Schema(description = "消费多少可用", required = true)
    @NotNull(message = "Bạn chưa nhập giá trị đơn tối thiểu")
    private BigDecimal least;

    @Schema(description = "优惠券金额", required = true)
    @NotNull(message = "Bạn chưa nhập số tiền giảm")
    private BigDecimal value;

    @Schema(description = "开始时间", required = true)
    @NotNull(message = "Bạn chưa chọn thời gian bắt đầu")
    private LocalDateTime startTime;

    @Schema(description = "结束时间", required = true)
    @NotNull(message = "Bạn chưa chọn thời gian kết thúc")
    private LocalDateTime endTime;

    @Schema(description = "创建时间", required = true)
    @NotNull(message = "Thiếu thời gian tạo")
    private LocalDateTime createTime;

    @Schema(description = "更新时间", required = true)
    @NotNull(message = "Thiếu thời gian cập nhật")
    private LocalDateTime updateTime;

    @Schema(description = "可用类型:0=通用,1=自取,2=外卖", required = true, example = "2")
    @NotNull(message = "Bạn chưa chọn hình thức áp dụng (0 = tất cả, 1 = tự đến lấy, 2 = giao hàng)")
    private Integer type;

    @Schema(description = "消耗积分", required = true)
    @NotNull(message = "Thiếu số điểm đã dùng")
    private Integer score;

    @Schema(description = "使用说明", required = true)
    @NotNull(message = "Bạn chưa nhập hướng dẫn sử dụng")
    private String instructions;

    @Schema(description = "图片", required = true)
    @NotNull(message = "Bạn chưa chọn ảnh")
    private String image;

    @Schema(description = "用户id", required = true, example = "20961")
    @NotNull(message = "Thiếu mã người dùng")
    private Integer userId;

    @Schema(description = "已使用:0=否,1=是", required = true, example = "1")
    @NotNull(message = "Bạn chưa chọn trạng thái sử dụng (0 = chưa dùng, 1 = đã dùng)")
    private Integer status;

    @Schema(description = "优惠券id", required = true, example = "23870")
    @NotNull(message = "Thiếu mã phiếu giảm giá")
    private Integer couponId;

    @Schema(description = "兑换码")
    private String exchangeCode;

}
