package co.yixiang.yshop.module.store.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 类型枚举
 */
@Getter
@AllArgsConstructor
public enum WithdrawalStatusEnum {
    STATUS_0(0,"Chờ duyệt"),
    STATUS_1(1,"Chờ tiền về tài khoản"),
    STATUS_2(2,"Đã từ chối"),
    STATUS_3(3,"Đã nhận tiền");

    private Integer value;
    private String desc;
}
