package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.module.order.service.storeorder.PayosChannels.Channel;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

/** Gọi API của payOS. Không gọi trong lúc đang giữ khóa cơ sở dữ liệu. */
@Component
public class PayosClient {
    /** Giới hạn cho cả lần gọi. Thời hạn của HttpRequest không tính phần thân, nên payOS ngừng giữa chừng sẽ treo mãi. */
    private static final Duration LIMIT = Duration.ofSeconds(12);
    private static final Pattern LINK_ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern ACCOUNT = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    private final PayosChannels channels;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    public PayosClient(PayosChannels channels) {
        this.channels = channels;
    }

    Created create(Channel channel, long orderCode, long amount, String description, long expiresAt) {
        String returnUrl = channels.returnUrl();
        var body = new TreeMap<String, Object>(Map.of("orderCode", orderCode, "amount", amount, "description", description,
                "returnUrl", returnUrl, "cancelUrl", returnUrl, "expiredAt", expiresAt));
        body.put("signature", PayosSignature.signRequest(amount, returnUrl, description, orderCode, returnUrl, channel.checksumKey()));
        var data = send(channel, "", body);
        String linkId = text(data, "paymentLinkId");
        String account = text(data, "accountNumber");
        String qrCode = text(data, "qrCode");
        String checkoutUrl = text(data, "checkoutUrl");
        if (number(data, "orderCode") != orderCode || number(data, "amount") != amount || !"VND".equals(text(data, "currency"))
                || !LINK_ID.matcher(linkId).matches() || !ACCOUNT.matcher(account).matches()
                || qrCode.isBlank() || qrCode.length() > 1024) {
            throw new PayosException("payOS trả về yêu cầu thanh toán không khớp");
        }
        boolean trusted = checkoutUrl.startsWith("https://pay.payos.vn/") && checkoutUrl.length() <= 255
                && checkoutUrl.chars().allMatch(c -> c > ' ' && c < 127);
        return new Created(linkId, account, qrCode, trusted ? checkoutUrl : null);
    }

    /** Trạng thái và các giao dịch đã vào, để bù khi thông báo của payOS bị lạc. Nơi gọi đọc từng giao dịch, một dòng hỏng không che các dòng khác. */
    Link link(Channel channel, long orderCode) {
        var data = send(channel, "/" + orderCode, null);
        if (number(data, "orderCode") != orderCode) {
            throw new PayosException("payOS trả về yêu cầu thanh toán của đơn khác");
        }
        String linkId = text(data, "id");
        var transactions = data.get("transactions") instanceof List<?> list
                ? list.stream().map(PayosSignature::object).toList() : List.<Map<String, Object>>of();
        return new Link(linkId, text(data, "status"), transactions);
    }

    void cancel(Channel channel, long orderCode) {
        send(channel, "/" + orderCode + "/cancel", Map.of("cancellationReason", "Don da thu tai quay hoac da huy"));
    }

    private Map<String, Object> send(Channel channel, String path, Map<String, Object> body) {
        var request = HttpRequest.newBuilder(URI.create(channels.api().toString().replaceAll("/+$", "")
                        + "/v2/payment-requests" + path))
                .header("x-client-id", channel.clientId()).header("x-api-key", channel.apiKey())
                .header("Content-Type", "application/json").header("Accept", "application/json");
        request = body == null ? request.GET() : request.POST(HttpRequest.BodyPublishers.ofByteArray(PayosSignature.write(body)));
        var call = http.sendAsync(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        try {
            var response = call.get(LIMIT.toSeconds(), TimeUnit.SECONDS);
            if (response.statusCode() / 100 != 2) {
                throw new PayosException("payOS trả về HTTP " + response.statusCode(), response.statusCode() >= 500);
            }
            var reply = PayosSignature.parse(response.body());
            if (!"00".equals(reply.get("code"))) {
                throw new PayosException("payOS từ chối: " + reply.get("code") + " " + reply.get("desc"));
            }
            var data = PayosSignature.object(reply.get("data"));
            PayosSignature.requireResponseData(data);
            if (!PayosSignature.matches(data, reply.get("signature"), channel.checksumKey())) {
                throw new PayosException("Chữ ký phản hồi của payOS không khớp");
            }
            return data;
        } catch (TimeoutException | ExecutionException failure) {
            call.cancel(true);
            var cause = failure.getCause() == null ? failure : failure.getCause();
            throw new PayosException("Không gọi được payOS: " + cause.getClass().getSimpleName(), true);
        } catch (IllegalArgumentException failure) {
            throw new PayosException("Không đọc được phản hồi của payOS");
        } catch (InterruptedException stopped) {
            call.cancel(true);
            Thread.currentThread().interrupt();
            throw new PayosException("Bị dừng khi đang gọi payOS");
        }
    }

    private static long number(Map<String, Object> data, String key) {
        return data.get(key) instanceof Number value ? value.longValue() : -1;
    }

    private static String text(Map<String, Object> data, String key) {
        return data.get(key) instanceof String value ? value : "";
    }

    record Created(String linkId, String accountNumber, String qrCode, String checkoutUrl) {}

    record Link(String linkId, String status, List<Map<String, Object>> transactions) {}

    /** Một giao dịch ngân hàng. Không giữ tên và số tài khoản của người chuyển vì quán không cần tới. */
    record Payment(long orderCode, String linkId, String reference, long amount, String currency,
                   String accountNumber, String virtualAccountNumber) {
        /** Báo {@link IllegalArgumentException} khi thiếu phần cần để ghi sổ. */
        static Payment of(long orderCode, String linkId, String currency, Map<String, Object> data) {
            var payment = new Payment(orderCode, linkId, text(data, "reference"), number(data, "amount"), currency,
                    text(data, "accountNumber"), text(data, "virtualAccountNumber"));
            if (orderCode <= 0 || payment.amount() <= 0 || payment.reference().isBlank() || !LINK_ID.matcher(linkId).matches()) {
                throw new IllegalArgumentException("incomplete payment");
            }
            return payment;
        }
    }

    static class PayosException extends RuntimeException {
        /** payOS đang không trả lời, các mã khác cũng sẽ lỗi như vậy. */
        final boolean unreachable;

        PayosException(String message) {
            this(message, false);
        }

        PayosException(String message, boolean unreachable) {
            super(message);
            this.unreachable = unreachable;
        }
    }
}
