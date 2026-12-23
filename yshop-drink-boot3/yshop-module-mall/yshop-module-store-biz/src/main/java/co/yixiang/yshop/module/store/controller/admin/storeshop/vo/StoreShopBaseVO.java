package co.yixiang.yshop.module.store.controller.admin.storeshop.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import static co.yixiang.yshop.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

/**
* 门店管理 Base VO，提供给添加、修改、详细的子 VO 使用
* 如果子 VO 存在差异的字段，请不要添加到这里，影响 Swagger 文档生成
*/
@Data
public class StoreShopBaseVO {

    @Schema(description = "店铺名称", required = true, example = "李四")
    @NotNull(message = "Bạn chưa nhập tên quán")
    private String name;

    @Schema(description = "店铺电话", required = true)
    @NotNull(message = "Bạn chưa nhập số điện thoại của quán")
    private String mobile;

    @Schema(description = "图片", required = true)
    @NotNull(message = "Bạn chưa chọn ảnh")
    private String image;

    @Schema(description = "多张图片", required = true)
    @NotNull(message = "Bạn chưa chọn bộ ảnh")
    private List<String> images;

    @Schema(description = "详细地址", required = true)
    @NotNull(message = "Bạn chưa nhập địa chỉ chi tiết")
    private String address;

    @Schema(description = "地图定位地址", required = true)
    @NotNull(message = "Bạn chưa chọn vị trí trên bản đồ")
    private String addressMap;

    @Schema(description = "经度", required = true)
    @NotNull(message = "Thiếu kinh độ")
    private String lng;

    @Schema(description = "纬度", required = true)
    @NotNull(message = "Thiếu vĩ độ")
    private String lat;

    @Schema(description = "外卖配送距离,单位为千米。0表示不送外卖", required = true)
    @NotNull(message = "Bạn chưa nhập bán kính giao hàng theo km (0 = không giao)")
    private Integer distance;

    @Schema(description = "起送价钱", required = true, example = "15157")
    private BigDecimal minPrice;

    @Schema(description = "配送价格", required = true, example = "11771")
    private BigDecimal deliveryPrice;

    @Schema(description = "公告", required = true)
    @NotNull(message = "Bạn chưa nhập thông báo")
    private String notice;

    @Schema(description = "是否营业:0=否,1=是", required = true, example = "2")
    @NotNull(message = "Bạn chưa chọn trạng thái quán (0 = đóng cửa, 1 = mở cửa)")
    private Integer status;

    @Schema(description = "管理员id", required = true, example = "22251")
    @NotNull(message = "Thiếu mã quản trị viên")
    private List<String> adminId;

    @Schema(description = "打印机id", required = true, example = "5596")
    //@NotNull(message = "打印机id不能为空")
    private String uniprintId;

    @Schema(description = "营业开始时间", required = true)
    @NotNull(message = "Bạn chưa nhập giờ mở cửa")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private Date startTime;

    @Schema(description = "营业结束时间", required = true)
    @NotNull(message = "Bạn chưa nhập giờ đóng cửa")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private Date endTime;

    @Schema(description = "余额", required = true, example = "5596")
    private BigDecimal balance;

}
