package co.yixiang.yshop.module.order.controller.admin.storeorder.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.format.NumberFormat;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
public class GuestDeliveryOrderExcelVO extends GuestOrderExcelVO {
    @ColumnWidth(40)
    @ExcelProperty(value = "Địa chỉ giao", order = 40)
    private String address;

    @NumberFormat("#,##0.00")
    @ExcelProperty(value = "Khoảng cách (km)", order = 45)
    private BigDecimal distance;

    @NumberFormat("#,##0")
    @ExcelProperty(value = "Phí giao (₫)", order = 70)
    private BigDecimal deliveryFee;
}
