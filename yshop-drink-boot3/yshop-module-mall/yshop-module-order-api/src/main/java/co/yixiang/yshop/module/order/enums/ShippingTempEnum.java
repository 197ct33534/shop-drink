package co.yixiang.yshop.module.order.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 运费模板类型枚举
 */
@Getter
@AllArgsConstructor
public enum ShippingTempEnum {
    TYPE_1(1,"Theo số lượng"),
    TYPE_2(2,"Theo khối lượng"),
    TYPE_3(3,"Theo thể tích");

    private Integer value;
    private String desc;
}
