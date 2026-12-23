package co.yixiang.yshop.module.express.kdniao.enums;


import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;


/**
 * <p> 物流状态枚举 </p>
 *
 * @author hupeng
 * @date 2023/7/219
 */
@Getter
@AllArgsConstructor
public enum KdniaoLogisticsStatusEnum {

    /**
     * 暂无轨迹信息
     */
    NO_TRACE(0, "Chưa có thông tin vận chuyển"),
    /**
     * 已揽收
     */
    HAVE_PAID(1, "Đã lấy hàng"),
    /**
     * 已揽收 -----------------------------------------------------------------------------
     */
    ON_THE_WAY(2, "Đang vận chuyển"),
    /**
     * 到达派件城市
     */
    ARRIVE_AT_THE_DISPATCH_CITY(201, "Đã đến thành phố của người nhận"),
    /**
     * 派件中
     */
    IN_THE_DELIVERY(202, "Đang giao hàng"),
    /**
     * 已放入快递柜或驿站
     */
    HAS_STORED(211, "Đã gửi tại tủ nhận hàng hoặc điểm nhận hàng"),
    /**
     * 签收 -----------------------------------------------------------------------------
     */
    SIGN(3, "Đã nhận hàng"),
    /**
     * 正常签收
     */
    SIGN_NORMAL(301, "Đã nhận hàng thành công"),
    /**
     * 派件异常后最终签收
     */
    SIGN_ABNORMAL(302, "Đã nhận hàng sau sự cố giao hàng"),
    /**
     * 代收签收
     */
    SIGN_COLLECTION(304, "Đã có người nhận thay"),
    /**
     * 快递柜或驿站签收
     */
    SIGN_STORED(311, "Đã nhận tại tủ hoặc điểm nhận hàng"),
    /**
     * 问题件 -----------------------------------------------------------------------------
     */
    PROBLEM_SHIPMENT(4, "Đơn gặp sự cố"),
    /**
     * 发货无信息
     */
    DELIVERY_NO_INFO(401, "Đã gửi hàng nhưng chưa có thông tin vận chuyển"),
    /**
     * 超时未签收
     */
    NO_SIGN_OVER_TIME(402, "Quá hạn nhận hàng"),
    /**
     * 超时未更新
     */
    NOT_UPDATED_DUE_TO_TIMEOUT(403, "Quá hạn cập nhật"),
    /**
     * 拒收(退件)
     */
    REJECTION(404, "Người nhận từ chối, hàng chuyển hoàn"),
    /**
     * 派件异常
     */
    SEND_A_ABNORMAL(405, "Gặp sự cố khi giao hàng"),
    /**
     * 退货签收
     */
    RETURN_TO_SIGN_FOR(406, "Đã nhận hàng hoàn"),
    /**
     * 退货未签收
     */
    RETURN_NOT_SIGNED_FOR(407, "Chưa nhận hàng hoàn"),
    /**
     * 快递柜或驿站超时未取
     */
    STORED_OVER_TIME(412, "Quá hạn lấy hàng tại tủ hoặc điểm nhận hàng"),
    /**
     * -
     */
    DEFAULT(0, "-");

    /**
     * 状态
     */
    private final Integer status;
    /**
     * 描述
     */
    private final String desc;

    private static final List<KdniaoLogisticsStatusEnum> LIST = new ArrayList();

    static {
        LIST.addAll(Arrays.asList(KdniaoLogisticsStatusEnum.values()));
    }

    /**
     * 根据物流状态查找相应枚举
     */
    public static KdniaoLogisticsStatusEnum getEnum(Integer status) {
        for (KdniaoLogisticsStatusEnum itemEnum : LIST) {
            if (itemEnum.getStatus().equals(status)) {
                return itemEnum;
            }
        }
        return KdniaoLogisticsStatusEnum.DEFAULT;
    }

}
