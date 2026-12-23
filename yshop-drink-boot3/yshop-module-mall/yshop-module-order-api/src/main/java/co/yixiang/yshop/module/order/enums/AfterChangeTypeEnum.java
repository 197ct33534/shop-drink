package co.yixiang.yshop.module.order.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 售后状态枚举
 */
@Getter
@AllArgsConstructor
public enum AfterChangeTypeEnum {
    STATE_0(0,"Đã tạo yêu cầu hậu mãi"),
    STATE_1(1,"Quản trị viên đã duyệt"),
    STATE_2(2,"Khách gửi hàng"),
    STATE_3(3,"Đã chuyển tiền"),
    STATE_4(4,"Không được duyệt"),
    STATE_5(5,"Khách đã rút yêu cầu");

    private Integer value;
    private String desc;
}
