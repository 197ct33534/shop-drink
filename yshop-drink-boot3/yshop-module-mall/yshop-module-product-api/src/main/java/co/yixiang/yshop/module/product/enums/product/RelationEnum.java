package co.yixiang.yshop.module.product.enums.product;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 产品收藏类型枚举
 */
@Getter
@AllArgsConstructor
public enum RelationEnum {
    COLLECT("collect","Yêu thích"),
    FOOT("foot","Đã xem");

    private String value;
    private String desc;
}
