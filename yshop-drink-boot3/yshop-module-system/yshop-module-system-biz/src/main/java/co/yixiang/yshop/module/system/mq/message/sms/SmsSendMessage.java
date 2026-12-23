package co.yixiang.yshop.module.system.mq.message.sms;

import co.yixiang.yshop.framework.common.core.KeyValue;
import lombok.Data;

import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * 短信发送消息
 *
 * @author yshop
 */
@Data
public class SmsSendMessage {

    /**
     * 短信日志编号
     */
    @NotNull(message = "Mã nhật ký SMS không được để trống")
    private Long logId;
    /**
     * 手机号
     */
    @NotNull(message = "Số điện thoại không được để trống")
    private String mobile;
    /**
     * 短信渠道编号
     */
    @NotNull(message = "ID kênh SMS không được để trống")
    private Long channelId;
    /**
     * 短信 API 的模板编号
     */
    @NotNull(message = "ID mẫu trên API SMS không được để trống")
    private String apiTemplateId;
    /**
     * 短信模板参数
     */
    private List<KeyValue<String, Object>> templateParams;

}
