package co.yixiang.yshop.module.shop.controller.admin.material.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 素材库 Excel VO
 *
 * @author yshop
 */
@Data
public class MaterialExcelVO {

    @ExcelProperty("Mã")
    private Long id;

    @ExcelProperty("Thời gian tạo")
    private LocalDateTime createTime;

    @ExcelProperty("Loại (1 = ảnh, 2 = video)")
    private String type;

    @ExcelProperty("Mã nhóm")
    private String groupId;

    @ExcelProperty("Tên tư liệu")
    private String name;

    @ExcelProperty("Liên kết tư liệu")
    private String url;

}
