package co.yixiang.yshop.module.coupon.controller.admin.couponuser.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import java.math.BigDecimal;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 用户领的优惠券 Excel VO
 *
 * @author yshop
 */
@Data
public class CouponUserExcelVO {

    @ExcelProperty("id")
    private Integer id;

    @ExcelProperty("Mã quán (0 = tất cả)")
    private String shopId;

    @ExcelProperty("Tên quán, cách nhau bằng dấu phẩy")
    private String shopName;

    @ExcelProperty("Tên phiếu giảm giá")
    private String title;

    @ExcelProperty("Giá trị đơn tối thiểu (VND)")
    private BigDecimal least;

    @ExcelProperty("Số tiền giảm (VND)")
    private BigDecimal value;

    @ExcelProperty("Thời gian bắt đầu")
    private Integer starttime;

    @ExcelProperty("Thời gian kết thúc")
    private Integer endtime;

    @ExcelProperty("Thời gian tạo")
    private Integer createtime;

    @ExcelProperty("Thời gian cập nhật")
    private Integer updatetime;

    @ExcelProperty("Áp dụng (0 = tất cả, 1 = tự đến lấy, 2 = giao hàng)")
    private Integer type;

    @ExcelProperty("Điểm đã dùng")
    private Integer score;

    @ExcelProperty("Hướng dẫn sử dụng")
    private String instructions;

    @ExcelProperty("Ảnh")
    private String image;

    @ExcelProperty("Mã người dùng")
    private Integer userId;

    @ExcelProperty("Trạng thái (0 = chưa dùng, 1 = đã dùng)")
    private Integer status;

    @ExcelProperty("Mã phiếu giảm giá")
    private Integer couponId;

    @ExcelProperty("Mã đổi phiếu")
    private String exchangeCode;

}
