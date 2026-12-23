package co.yixiang.yshop.module.score.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.stream.Stream;

/**
 * @author hupeng
 * 订单相关枚举
 */
@Getter
@AllArgsConstructor
public enum OrderStatusEnum {

    STATUS__1(-1,"Tất cả đơn"),
    STATUS_0(0,"Chờ gửi hàng"),
    STATUS_1(1,"Chờ nhận hàng"),
    STATUS_2(2,"Đã hoàn tất"),
    STATUS_6(6,"Đã xóa");



    private Integer value;
    private String desc;

    public static OrderStatusEnum toType(int value) {
        return Stream.of(OrderStatusEnum.values())
                .filter(p -> p.value == value)
                .findAny()
                .orElse(null);
    }


}
