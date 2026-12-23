package co.yixiang.yshop.module.shop.controller.admin.materialgroup.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 素材分组 Excel VO
 *
 * @author yshop
 */
@Data
public class MaterialGroupExcelVO {

    @ExcelProperty("Mã")
    private Long id;

    @ExcelProperty("Thời gian tạo")
    private LocalDateTime createTime;

    @ExcelProperty("Tên nhóm")
    private String name;

}
