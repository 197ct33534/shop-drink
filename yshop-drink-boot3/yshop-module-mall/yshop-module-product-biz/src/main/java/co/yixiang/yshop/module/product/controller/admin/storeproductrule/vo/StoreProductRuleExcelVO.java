package co.yixiang.yshop.module.product.controller.admin.storeproductrule.vo;

import co.yixiang.yshop.framework.excel.core.convert.JsonConvert;
import com.alibaba.fastjson.JSONArray;
import lombok.*;

import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 商品规则值(规格) Excel VO
 *
 * @author yshop
 */
@Data
public class StoreProductRuleExcelVO {

    @ExcelProperty("ID quy tắc")
    private Integer id;

    @ExcelProperty("Tên tùy chọn")
    private String ruleName;

    @ExcelProperty(value = "Giá trị tùy chọn", converter = JsonConvert.class)
    private JSONArray ruleValue;

    @ExcelProperty("Ngày tạo")
    private LocalDateTime createTime;

}
