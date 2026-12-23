package co.yixiang.yshop.module.order.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 售后状态枚举
 */
@Getter
@AllArgsConstructor
public enum AfterStatusEnum {
    STATE_0(0,"Bình thường"),
    STATE_1(1,"Khách đã hủy"),
    STATE_2(2,"Quán từ chối");

    private Integer value;
    private String desc;
}
