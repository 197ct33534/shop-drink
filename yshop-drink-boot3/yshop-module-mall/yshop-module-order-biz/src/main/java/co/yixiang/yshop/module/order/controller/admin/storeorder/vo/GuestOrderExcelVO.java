package co.yixiang.yshop.module.order.controller.admin.storeorder.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.format.DateTimeFormat;
import com.alibaba.excel.annotation.format.NumberFormat;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import com.alibaba.excel.annotation.write.style.ContentStyle;
import com.alibaba.excel.enums.BooleanEnum;
import com.alibaba.excel.enums.poi.VerticalAlignmentEnum;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Một dòng trong tệp Excel đơn gọi bằng QR. Lớp con thêm cột riêng của đơn tại bàn và đơn giao hàng. */
@Data
@ColumnWidth(18)
@ContentStyle(wrapped = BooleanEnum.TRUE, verticalAlignment = VerticalAlignmentEnum.TOP)
public class GuestOrderExcelVO {
    @ColumnWidth(36)
    @ExcelProperty(value = "Mã đơn", order = 10)
    private String orderId;

    @ColumnWidth(14)
    @ExcelProperty(value = "Số nhận món", order = 20)
    private Long numberId;

    @ColumnWidth(24)
    @ExcelProperty(value = "Chi nhánh", order = 30)
    private String shopName;

    @ColumnWidth(52)
    @ExcelProperty(value = "Món đã gọi", order = 50)
    private String items;

    @ColumnWidth(8)
    @ExcelProperty(value = "Số ly", order = 60)
    private Integer quantity;

    @ColumnWidth(22)
    @NumberFormat("#,##0")
    @ExcelProperty(value = "Số tiền phải trả (₫)", order = 80)
    private BigDecimal total;

    @ColumnWidth(24)
    @ExcelProperty(value = "Trạng thái thanh toán", order = 90)
    private String paymentStatus;

    @ColumnWidth(24)
    @ExcelProperty(value = "Phương thức thanh toán", order = 100)
    private String paymentMethod;

    @DateTimeFormat("dd/MM/yyyy HH:mm")
    @ExcelProperty(value = "Giờ đặt đơn", order = 110)
    private LocalDateTime createTime;

    @DateTimeFormat("dd/MM/yyyy HH:mm")
    @ExcelProperty(value = "Giờ thu tiền", order = 120)
    private LocalDateTime payTime;

    @ExcelProperty(value = "Pha chế", order = 130)
    private String preparationStatus;
}
