package co.yixiang.yshop.module.order.controller.admin.storeorder.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class GuestDeskOrderExcelVO extends GuestOrderExcelVO {
    @ExcelProperty(value = "Bàn", order = 40)
    private String tableLabel;
}
