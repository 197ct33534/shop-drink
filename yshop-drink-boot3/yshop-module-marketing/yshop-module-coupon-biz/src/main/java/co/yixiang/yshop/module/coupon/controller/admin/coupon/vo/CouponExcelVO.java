package co.yixiang.yshop.module.coupon.controller.admin.coupon.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 优惠券 Excel VO
 *
 * @author yshop
 */
@Data
public class CouponExcelVO {

    @ExcelProperty("id")
    private Long id;

    @ExcelProperty("Mã quán (0 = tất cả)")
    private String shopId;

    @ExcelProperty("Tên quán, cách nhau bằng dấu phẩy")
    private String shopName;

    @ExcelProperty("Tên phiếu giảm giá")
    private String title;

    @ExcelProperty("Đang phát hành")
    private Integer isSwitch;

    @ExcelProperty("Giá trị đơn tối thiểu (VND)")
    private BigDecimal least;

    @ExcelProperty("Số tiền giảm (VND)")
    private BigDecimal value;

    @ExcelProperty("Thời gian bắt đầu")
    private LocalDateTime startTime;

    @ExcelProperty("Thời gian kết thúc")
    private LocalDateTime endTime;

    @ExcelProperty("Thời gian tạo")
    private LocalDateTime createTime;

    @ExcelProperty("Độ ưu tiên")
    private Integer weigh;

    @ExcelProperty("Áp dụng (0 = tất cả, 1 = tự đến lấy, 2 = giao hàng)")
    private Integer type;

    @ExcelProperty("Mã đổi phiếu")
    private String exchangeCode;

    @ExcelProperty("Đã nhận")
    private Integer receive;

    @ExcelProperty("Số lượng phát hành")
    private Integer distribute;

    @ExcelProperty("Điểm cần đổi")
    private Integer score;

    @ExcelProperty("Hướng dẫn sử dụng")
    private String instructions;

    @ExcelProperty("Ảnh")
    private String image;

    @ExcelProperty("Giới hạn nhận mỗi người")
    private Integer limit;

}
