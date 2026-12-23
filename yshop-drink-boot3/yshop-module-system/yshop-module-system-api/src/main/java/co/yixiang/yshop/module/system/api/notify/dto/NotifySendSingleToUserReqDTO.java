package co.yixiang.yshop.module.system.api.notify.dto;

import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

/**
 * 站内信发送给 Admin 或者 Member 用户
 *
 * @author xrcoder
 */
@Data
public class NotifySendSingleToUserReqDTO {

    /**
     * 用户编号
     */
    @NotNull(message = "Mã người dùng không được để trống")
    private Long userId;

    /**
     * 站内信模板编号
     */
    @NotEmpty(message = "ID mẫu tin nhắn nội bộ không được để trống")
    private String templateCode;

    /**
     * 站内信模板参数
     */
    private Map<String, Object> templateParams;
}
