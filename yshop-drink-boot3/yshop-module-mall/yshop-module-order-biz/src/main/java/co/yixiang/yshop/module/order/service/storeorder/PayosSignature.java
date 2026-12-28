package co.yixiang.yshop.module.order.service.storeorder;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Chữ ký của payOS, làm đúng theo thư viện Java chính thức (payOSHQ/payos-lib-java): xếp trường theo tên, nối
 * {@code tên=giá trị} bằng dấu &, giá trị trống thành chuỗi rỗng, HMAC-SHA256 dạng hex.
 */
final class PayosSignature {
    private static final ObjectMapper JSON = new ObjectMapper().enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION);
    private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_]+");
    private static final long MAX_SAFE_INTEGER = 9_007_199_254_740_991L;

    private PayosSignature() {}

    /** Báo {@link IllegalArgumentException} khi không phải một đối tượng JSON, hoặc có hai trường cùng tên. */
    static Map<String, Object> parse(byte[] body) {
        try {
            var parsed = JSON.readValue(body, new TypeReference<TreeMap<String, Object>>() {});
            if (parsed == null) {
                throw new IllegalArgumentException("empty JSON");
            }
            return parsed;
        } catch (IOException malformed) {
            throw new IllegalArgumentException("malformed JSON", malformed);
        }
    }

    /**
     * Dữ liệu nhận qua thông báo chỉ gồm chữ và số nguyên, và chữ không có dấu bằng. Chuỗi ký không mã hóa ký tự, nên giá trị
     * có dấu bằng có thể bị xếp lại thành trường khác mà chữ ký vẫn khớp.
     */
    static void requireWebhookData(Map<String, Object> data) {
        data.forEach((key, value) -> {
            boolean valid = value == null || value instanceof String text && text.indexOf('=') < 0 || safeInteger(value);
            if (!KEY.matcher(key).matches() || !valid) {
                throw new IllegalArgumentException("unsupported field");
            }
        });
    }

    /**
     * Dữ liệu payOS trả lời máy chủ. Đường truyền đã được xác thực bằng https nên không ai xếp lại được trường, và nội dung
     * chuyển khoản có dấu bằng vẫn phải đọc được, nếu không khoản đó mất dấu.
     */
    static void requireResponseData(Map<String, Object> data) {
        data.forEach((key, value) -> {
            if (value instanceof List<?> list) {
                requireKey(key);
                for (Object item : list) {
                    object(item).forEach(PayosSignature::requireScalar);
                }
            } else {
                requireScalar(key, value);
            }
        });
    }

    static boolean matches(Map<String, Object> data, Object signature, String key) {
        return signature instanceof String text && MessageDigest.isEqual(
                sign(data, key).getBytes(StandardCharsets.US_ASCII), text.getBytes(StandardCharsets.UTF_8));
    }

    static String sign(Map<String, Object> data, String key) {
        var text = new StringBuilder();
        new TreeMap<>(data).forEach((name, value) ->
                text.append(text.isEmpty() ? "" : "&").append(name).append('=').append(text(value)));
        return hmac(text.toString(), key);
    }

    static String signRequest(long amount, String cancelUrl, String description, long orderCode, String returnUrl, String key) {
        return hmac("amount=" + amount + "&cancelUrl=" + cancelUrl + "&description=" + description
                + "&orderCode=" + orderCode + "&returnUrl=" + returnUrl, key);
    }

    static byte[] write(Object value) {
        try {
            return JSON.writeValueAsBytes(value);
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> object(Object value) {
        if (value instanceof Map<?, ?>) {
            return (Map<String, Object>) value;
        }
        throw new IllegalArgumentException("object expected");
    }

    private static String text(Object value) {
        if (value instanceof List<?> list) {
            return new String(write(list.stream().map(item -> new TreeMap<>(object(item))).toList()), StandardCharsets.UTF_8);
        }
        // Thư viện Node coi cả chữ "null" và "undefined" là trống.
        return value == null || value.equals("null") || value.equals("undefined") ? "" : value.toString();
    }

    private static void requireKey(String key) {
        if (!KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("unsupported key");
        }
    }

    private static void requireScalar(String key, Object value) {
        requireKey(key);
        if (value != null && !(value instanceof Boolean) && !safeInteger(value)
                && !(value instanceof String)) {
            throw new IllegalArgumentException("unsupported field");
        }
    }

    private static boolean safeInteger(Object value) {
        return (value instanceof Integer || value instanceof Long) && Math.abs(((Number) value).longValue()) <= MAX_SAFE_INTEGER;
    }

    private static String hmac(String text, String key) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException unavailable) {
            throw new IllegalStateException("HMAC unavailable", unavailable);
        }
    }
}
