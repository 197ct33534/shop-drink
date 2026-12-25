package co.yixiang.yshop.framework.web.core.handler;

import jakarta.validation.MessageInterpolator;

import java.util.Locale;

/** Đọc thông báo kiểm tra dữ liệu bằng tiếng Việt, dù yêu cầu hay máy chủ đang dùng ngôn ngữ nào. */
public class VietnameseMessageInterpolator implements MessageInterpolator {

    private static final Locale VIETNAMESE = new Locale("vi", "VN");

    private final MessageInterpolator messages;

    public VietnameseMessageInterpolator(MessageInterpolator messages) {
        this.messages = messages;
    }

    @Override
    public String interpolate(String messageTemplate, Context context) {
        return messages.interpolate(messageTemplate, context, VIETNAMESE);
    }

    @Override
    public String interpolate(String messageTemplate, Context context, Locale locale) {
        return messages.interpolate(messageTemplate, context, VIETNAMESE);
    }
}
