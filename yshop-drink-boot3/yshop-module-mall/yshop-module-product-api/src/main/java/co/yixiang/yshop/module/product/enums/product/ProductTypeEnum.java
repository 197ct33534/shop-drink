package co.yixiang.yshop.module.product.enums.product;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 产品类型枚举
 */

@Getter
@AllArgsConstructor
public enum ProductTypeEnum {

    PINK("pink","Mua chung"),

    SECKILL("seckill","Ưu đãi chớp nhoáng"),

    COMBINATION("combination","Món mua chung");

    private String value;
    private String desc;
}
