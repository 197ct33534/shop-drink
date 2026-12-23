package co.yixiang.yshop.module.system.mq.message.mail;

import lombok.Data;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 邮箱发送消息
 *
 * @author yshop
 */
@Data
public class MailSendMessage {

    /**
     * 邮件日志编号
     */
    @NotNull(message = "Mã nhật ký email không được để trống")
    private Long logId;
    /**
     * 接收邮件地址
     */
    @NotNull(message = "Địa chỉ email người nhận không được để trống")
    private String mail;
    /**
     * 邮件账号编号
     */
    @NotNull(message = "Mã tài khoản email không được để trống")
    private Long accountId;

    /**
     * 邮件发件人
     */
    private String nickname;
    /**
     * 邮件标题
     */
    @NotEmpty(message = "Tiêu đề email không được để trống")
    private String title;
    /**
     * 邮件内容
     */
    @NotEmpty(message = "Nội dung email không được để trống")
    private String content;

}
