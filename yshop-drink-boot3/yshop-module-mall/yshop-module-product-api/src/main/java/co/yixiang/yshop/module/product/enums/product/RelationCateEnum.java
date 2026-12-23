package co.yixiang.yshop.module.product.enums.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 产品收藏类型枚举
 */
@Getter
@AllArgsConstructor
public enum RelationCateEnum {
    COMMON("common","Món thường"),
    SECKILL("seckill","Món ưu đãi chớp nhoáng"),
    BARGAIN("bargain","Món trả giá"),
    PINK("pink","Món mua chung");

    private String value;
    private String desc;
}
