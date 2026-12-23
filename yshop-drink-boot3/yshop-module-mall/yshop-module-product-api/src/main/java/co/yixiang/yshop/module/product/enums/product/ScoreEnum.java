package co.yixiang.yshop.module.product.enums.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 产品相关规格类型枚举
 */
@Getter
@AllArgsConstructor
public enum ScoreEnum {
    DEFAULT_0(0,"0 điểm"),
    DEFAULT_1(1,"1 điểm"),
    DEFAULT_2(2,"2 điểm"),
    DEFAULT_3(3,"3 điểm"),
    DEFAULT_4(4,"4 điểm"),
    DEFAULT_5(5,"5 điểm");

    private Integer value;
    private String desc;
}
