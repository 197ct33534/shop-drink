package co.yixiang.yshop.module.order.controller.admin.storeorder.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.format.DateTimeFormat;
import com.alibaba.excel.annotation.format.NumberFormat;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Mọi đơn quầy phục vụ: khách quét QR và nhân viên nhập, tại bàn và mang đi. */
@Data
@EqualsAndHashCode(callSuper = true)
public class CounterHistoryExcelVO extends GuestOrderExcelVO {
    @ExcelProperty(value = "Nơi nhận", order = 40)
    private String place;

    @ExcelProperty(value = "Nguồn đơn", order = 45)
    private String source;

    @ColumnWidth(18)
    @NumberFormat("#,##0")
    @ExcelProperty(value = "Đã thu (₫)", order = 82)
    private BigDecimal collected;

    @ColumnWidth(18)
    @NumberFormat("#,##0")
    @ExcelProperty(value = "Còn phải thu (₫)", order = 84)
    private BigDecimal remaining;

    @ColumnWidth(18)
    @NumberFormat("#,##0")
    @ExcelProperty(value = "Đã hoàn (₫)", order = 122)
    private BigDecimal refunded;

    @ColumnWidth(24)
    @ExcelProperty(value = "Phương thức hoàn", order = 124)
    private String refundMethod;

    @DateTimeFormat("dd/MM/yyyy HH:mm")
    @ExcelProperty(value = "Giờ hoàn tiền", order = 126)
    private LocalDateTime refundTime;
}
