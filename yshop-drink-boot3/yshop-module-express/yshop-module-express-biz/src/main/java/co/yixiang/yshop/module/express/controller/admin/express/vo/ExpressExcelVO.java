package co.yixiang.yshop.module.express.controller.admin.express.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 快递公司 Excel VO
 *
 * @author yshop
 */
@Data
public class ExpressExcelVO {

    @ExcelProperty("ID đơn vị vận chuyển")
    private Integer id;

    @ExcelProperty("Tên viết tắt")
    private String code;

    @ExcelProperty("Tên đầy đủ")
    private String name;

    @ExcelProperty("Thứ tự hiển thị")
    private Integer sort;

    @ExcelProperty("Ngày tạo")
    private LocalDateTime createTime;

}
