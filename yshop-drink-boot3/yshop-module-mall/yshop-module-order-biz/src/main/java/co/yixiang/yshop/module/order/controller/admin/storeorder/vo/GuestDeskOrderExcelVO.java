package co.yixiang.yshop.module.order.controller.admin.storeorder.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.format.NumberFormat;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
public class GuestDeskOrderExcelVO extends GuestOrderExcelVO {
    @ExcelProperty(value = "Bàn", order = 40)
    private String tableLabel;

    @ColumnWidth(18)
    @NumberFormat("#,##0")
    @ExcelProperty(value = "Đã hoàn (₫)", order = 122)
    private BigDecimal refunded;
}
