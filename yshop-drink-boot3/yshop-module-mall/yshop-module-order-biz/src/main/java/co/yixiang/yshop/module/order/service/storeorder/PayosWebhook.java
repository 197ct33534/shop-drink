package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.module.order.service.storeorder.PayosChannels.Channel;
import co.yixiang.yshop.module.order.service.storeorder.PayosClient.Payment;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Nhận thông báo của payOS, và tự hỏi lại khi thông báo không tới. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PayosWebhook {
    private static final int MAX_BODY = 16_384;
    /** payOS gửi giao dịch mẫu này khi lưu địa chỉ nhận thông báo. */
    private static final long SAMPLE_ORDER = 123;
    private static final String SAMPLE_LINK = "124c33293c43417ab7879e14c8d9eb18";

    private final PayosChannels channels;
    private final PayosPayments payments;

    /**
     * Báo {@link IllegalArgumentException} khi dữ liệu sai và {@link SecurityException} khi chữ ký sai.
     * Lỗi khác nghĩa là chưa ghi được, nơi gọi phải trả mã lỗi để payOS gửi lại.
     */
    public Reply receive(byte[] body) {
        if (!channels.enabled()) {
            return new Reply("DISABLED", null);
        }
        if (body == null || body.length == 0 || body.length > MAX_BODY) {
            throw new IllegalArgumentException("body size");
        }
        var root = PayosSignature.parse(body);
        var data = PayosSignature.object(root.get("data"));
        Channel channel = channels.all().stream()
                .filter(each -> PayosSignature.matches(data, root.get("signature"), each.checksumKey()))
                .findFirst().orElse(null);
        long orderCode = data.get("orderCode") instanceof Number number ? number.longValue() : 0;
        try {
            PayosSignature.requireWebhookData(data);
        } catch (IllegalArgumentException unsupported) {
            // Ví dụ khách sửa nội dung chuyển khoản thành có dấu bằng. Không ghi theo thông báo này, nhưng tiền có thể là thật.
            if (channel != null) {
                log.warn("Thông báo payOS của mã {} có nội dung không nhận được, sẽ hỏi lại payOS.", orderCode);
                payments.recheck(channel, orderCode);
            }
            throw unsupported;
        }
        if (channel == null) {
            throw new SecurityException("signature");
        }
        if (!"00".equals(root.get("code")) || !"00".equals(data.get("code"))) {
            log.info("payOS báo giao dịch không thành công cho mã {}", data.get("orderCode"));
            return new Reply("IGNORED", null);
        }
        String linkId = data.get("paymentLinkId") instanceof String text ? text : "";
        if (orderCode == SAMPLE_ORDER && SAMPLE_LINK.equals(linkId)) {
            return new Reply("SAMPLE", null);
        }
        var outcome = payments.settle(channel, Payment.of(orderCode, linkId, String.valueOf(data.get("currency")), data));
        return new Reply(outcome.outcome(), outcome.reason());
    }

    @Scheduled(initialDelayString = "${YSHOP_PAYOS_CHECK_MS:15000}", fixedDelayString = "${YSHOP_PAYOS_CHECK_MS:15000}")
    public void check() {
        if (channels.enabled()) {
            payments.check(30);
        }
    }

    public record Reply(String outcome, String reason) {}
}
