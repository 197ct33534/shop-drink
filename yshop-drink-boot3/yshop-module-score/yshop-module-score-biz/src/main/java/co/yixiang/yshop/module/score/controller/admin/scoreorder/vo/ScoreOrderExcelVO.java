package co.yixiang.yshop.module.score.controller.admin.scoreorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 积分商城订单 Excel VO
 *
 * @author yshop
 */
@Data
public class ScoreOrderExcelVO {

    @ExcelProperty("ID")
    private Long id;

    @ExcelProperty("ID người dùng")
    private Integer userId;

    @ExcelProperty("ID quà đổi điểm")
    private Integer productId;

    @ExcelProperty("Số lượng")
    private Integer number;

    @ExcelProperty("Điểm mỗi sản phẩm")
    private Integer score;

    @ExcelProperty("Tổng điểm đã dùng")
    private Integer totalScore;

    @ExcelProperty("IP đặt đơn")
    private String ip;

    @ExcelProperty("Mã vận đơn")
    private String expressNumber;

    @ExcelProperty("Đơn vị vận chuyển")
    private String expressCompany;

    @ExcelProperty("Tên người nhận")
    private String customerName;

    @ExcelProperty("Số điện thoại người nhận")
    private String customerPhone;

    @ExcelProperty("Địa chỉ giao")
    private String customerAddress;

    @ExcelProperty("Trạng thái (0 = Đã hủy, 1 = Bình thường)")
    private Boolean status;

    @ExcelProperty("Đã thanh toán (0 = Không)")
    private Integer havePaid;

    @ExcelProperty("Đã gửi hàng (0 = Không)")
    private Integer haveDelivered;

    @ExcelProperty("Đã nhận hàng (0 = Không)")
    private Integer haveReceived;

    @ExcelProperty("Ngày tạo")
    private LocalDateTime createTime;

}
