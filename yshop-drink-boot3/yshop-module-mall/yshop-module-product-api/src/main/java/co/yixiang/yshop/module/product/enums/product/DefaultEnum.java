package co.yixiang.yshop.module.product.enums.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 产品相关规格类型枚举
 */
@Getter
@AllArgsConstructor
public enum DefaultEnum {
    DEFAULT_0(0,"Giá trị mặc định 0"),
    DEFAULT_1(1,"Giá trị mặc định 1");

    private Integer value;
    private String desc;
}
