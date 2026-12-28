package co.yixiang.yshop.module.order.controller.app.tableorder;

import co.yixiang.yshop.framework.apilog.core.annotation.ApiAccessLog;
import co.yixiang.yshop.module.order.service.storeorder.PayosWebhook;
import jakarta.annotation.security.PermitAll;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Địa chỉ đăng ký với payOS. Khác các API khác, mã HTTP có ý nghĩa: payOS coi mọi mã 2XX là đã nhận,
 * nên chỉ trả 2XX khi giao dịch đã ghi xong hoặc chắc chắn không cần ghi.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/payos")
public class AppPayosWebhookController {
    private final PayosWebhook webhook;

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/webhook")
    public ResponseEntity<PayosWebhook.Reply> receive(@RequestBody(required = false) byte[] body) {
        try {
            var reply = webhook.receive(body);
            return ResponseEntity.status("DISABLED".equals(reply.outcome()) ? HttpStatus.NOT_FOUND : HttpStatus.OK).body(reply);
        } catch (SecurityException invalidSignature) {
            log.warn("Từ chối thông báo payOS vì chữ ký không khớp kênh nào.");
            return reply(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE");
        } catch (IllegalArgumentException invalidData) {
            log.warn("Từ chối thông báo payOS vì dữ liệu không hợp lệ.");
            return reply(HttpStatus.BAD_REQUEST, "INVALID_DATA");
        } catch (RuntimeException failure) {
            log.error("Chưa ghi được thông báo payOS, chờ gửi lại.", failure);
            return reply(HttpStatus.SERVICE_UNAVAILABLE, "RETRY");
        }
    }

    private static ResponseEntity<PayosWebhook.Reply> reply(HttpStatus status, String outcome) {
        return ResponseEntity.status(status).body(new PayosWebhook.Reply(outcome, null));
    }
}
