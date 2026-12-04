package co.yixiang.yshop.module.score.controller.admin.scoreproduct.vo;

import lombok.Data;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 积分产品 Excel VO
 *
 * @author yshop
 */
@Data
public class ScoreProductExcelVO {

    @ExcelProperty("ID")
    private Long id;

    @ExcelProperty("Tên quà đổi điểm")
    private String title;

    @ExcelProperty("Ảnh chính")
    private String image;

    @ExcelProperty("Bộ ảnh")
    private String images;

    @ExcelProperty("Mô tả chi tiết")
    private String desc;

    @ExcelProperty("Điểm cần đổi")
    private Integer score;

    @ExcelProperty("Thứ tự hiển thị")
    private Integer weigh;

    @ExcelProperty("Tồn kho")
    private Integer stock;

    @ExcelProperty("Số lượng đã đổi")
    private Integer sales;

    @ExcelProperty("Đang mở đổi (0 = Không, 1 = Có)")
    private Integer isSwitch;

    @ExcelProperty("Ngày tạo")
    private LocalDateTime createTime;

}
