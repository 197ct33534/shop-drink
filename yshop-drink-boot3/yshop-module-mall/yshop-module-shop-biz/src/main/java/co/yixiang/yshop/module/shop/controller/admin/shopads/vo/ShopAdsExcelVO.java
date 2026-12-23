package co.yixiang.yshop.module.shop.controller.admin.shopads.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 广告图管理 Excel VO
 *
 * @author yshop
 */
@Data
public class ShopAdsExcelVO {

    @ExcelProperty("id")
    private Long id;

    @ExcelProperty("Ảnh")
    private String image;

    @ExcelProperty("Hiển thị")
    private Integer isSwitch;

    @ExcelProperty("Độ ưu tiên")
    private Integer weigh;

    @ExcelProperty("Mã quán áp dụng, cách nhau bằng dấu phẩy (0 = tất cả)")
    private String shopId;

    @ExcelProperty("Thời gian thêm")
    private LocalDateTime createTime;

}
