package co.yixiang.yshop.module.product.controller.admin.storeproduct.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品 Excel VO
 *
 * @author yshop
 */
@Data
public class StoreProductExcelVO {

    @ExcelProperty("ID món")
    private Long id;

    @ExcelProperty("Ảnh món")
    private String image;

    @ExcelProperty("Tên món")
    private String storeName;

    @ExcelProperty("Giá bán")
    private BigDecimal price;

    @ExcelProperty("Đơn vị tính")
    private String unitName;

    @ExcelProperty("Đã bán")
    private Integer sales;

    @ExcelProperty("Tồn kho")
    private Integer stock;

    @ExcelProperty("Ngày tạo")
    private LocalDateTime createTime;

    @ExcelProperty("Miễn phí giao hàng")
    private Integer isPostage;

}
