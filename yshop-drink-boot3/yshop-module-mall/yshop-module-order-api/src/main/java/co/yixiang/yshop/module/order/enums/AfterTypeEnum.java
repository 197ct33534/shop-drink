package co.yixiang.yshop.module.order.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 售后类型枚举
 */
@Getter
@AllArgsConstructor
public enum AfterTypeEnum {
    TYPE_1(1,"Đồng ý"),
    TYPE_2(2,"Từ chối"),
    SERVICE_TYPE_0(0,"Chỉ hoàn tiền"),
    SERVICE_TYPE_1(1,"Trả hàng và hoàn tiền");

    private Integer value;
    private String desc;
}
