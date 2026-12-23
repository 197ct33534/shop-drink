package co.yixiang.yshop.module.order.controller.admin.storeorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Schema(description = "管理后台 - 订单退款 Request VO")
@Data
@ToString(callSuper = true)
public class StoreOrderRefundVO {

    @Schema(description = "订单ID", required = true, example = "31716")
    @NotNull(message = "Thiếu mã đơn hàng")
    private Long id;

    @Schema(description = "退款金额", required = true, example = "31716")
    @NotNull(message = "Bạn chưa nhập số tiền hoàn")
    private BigDecimal payPrice;

}
