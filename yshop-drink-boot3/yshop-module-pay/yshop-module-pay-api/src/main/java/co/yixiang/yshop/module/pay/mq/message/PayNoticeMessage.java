package co.yixiang.yshop.module.pay.mq.message;

import co.yixiang.yshop.framework.mq.redis.core.stream.AbstractRedisStreamMessage;
import lombok.Data;

import jakarta.validation.constraints.NotNull;

@Data
public class PayNoticeMessage extends AbstractRedisStreamMessage {

    /**
     * 订单编号
     */
    @NotNull(message = "Bạn chưa nhập mã đơn hàng")
    private String orderId;

    //支付类型
    private String payType;

    @Override
    public String getStreamKey() {
        return "order.pay.notice";
    }
}
