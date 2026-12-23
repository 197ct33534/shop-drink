package co.yixiang.yshop.module.product.enums.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 产品相关规格类型枚举
 */
@Getter
@AllArgsConstructor
public enum SpecTypeEnum {
    TYPE_0(0,"Một phiên bản"),
    TYPE_1(1,"Nhiều phiên bản");

    private Integer value;
    private String desc;
}
