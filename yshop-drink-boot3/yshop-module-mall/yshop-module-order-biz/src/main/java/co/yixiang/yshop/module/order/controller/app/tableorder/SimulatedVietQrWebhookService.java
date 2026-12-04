package co.yixiang.yshop.module.order.controller.app.tableorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.regex.Pattern;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/** Local fixture protocol only. This is not a payOS webhook payload or signature. */
@Service
@RequiredArgsConstructor
public class SimulatedVietQrWebhookService {
    private static final ErrorCode DISABLED = new ErrorCode(403, "Webhook VietQR mô phỏng chưa được bật.");
    private static final ErrorCode INVALID_SIGNATURE = new ErrorCode(401, "Chữ ký webhook không hợp lệ.");
    private static final ErrorCode INVALID_EVENT = new ErrorCode(400, "Dữ liệu webhook không hợp lệ.");
    private static final ErrorCode REFERENCE_CONFLICT = new ErrorCode(409, "Mã giao dịch đã gắn với dữ liệu khác.");
    private static final Pattern CODE = Pattern.compile("[1-9][0-9]{0,15}");
    private static final Pattern AMOUNT = Pattern.compile("[1-9][0-9]{0,8}");
    private static final Pattern CURRENCY = Pattern.compile("[A-Z]{3}");
    private static final Pattern SIGNATURE = Pattern.compile("[a-f0-9]{64}");
    private static final Pattern IDENTITY = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern REFERENCE = Pattern.compile("[A-Za-z0-9_-]{1,96}");

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    @Value("${YSHOP_GUEST_VIETQR_MODE:off}")
    private String mode;

    @Value("${YSHOP_GUEST_VIETQR_SIMULATED_CHECKSUM_KEY:}")
    private String checksumKey;

    @Transactional
    public Result receive(byte[] body, String signature) {
        byte[] key = checksumKey.getBytes(StandardCharsets.UTF_8);
        if (!"simulated".equals(mode) || key.length < 32) {
            throw exception(DISABLED);
        }
        if (body == null || body.length == 0 || body.length > 2_048
                || !matches(SIGNATURE, signature)
                || !MessageDigest.isEqual(sign(body, key), HexFormat.of().parseHex(signature))) {
            throw exception(INVALID_SIGNATURE);
        }
        Event event = parse(body);
        long orderCode = Long.parseLong(event.orderCode());
        var amount = new BigDecimal(event.amount());
        String hash = DigestUtil.sha256Hex(String.join("\n", event.orderCode(), event.linkId(),
                event.reference(), event.receiver(), event.amount(), event.currency()));
        var replay = findReplay(event.reference(), hash, false);
        if (replay != null) {
            return replay;
        }

        var intentOrder = jdbc.query("""
                SELECT order_id FROM yshop_store_guest_vietqr_intent
                WHERE provider='SIMULATED' AND order_code=?
                """, (rs, row) -> rs.getLong("order_id"), orderCode).stream().findFirst().orElse(null);
        Order order = intentOrder == null ? null : lockOrder(intentOrder);
        // Use a current read after the shared order lock to see a concurrent prior settlement.
        Intent intent = order == null ? null : jdbc.query("""
                SELECT shop_id, provider_link_id, amount, status, created_at
                FROM yshop_store_guest_vietqr_intent WHERE order_id=? FOR UPDATE
                """, (rs, row) -> new Intent(rs.getLong("shop_id"), rs.getString("provider_link_id"),
                rs.getBigDecimal("amount"), rs.getString("status"),
                rs.getObject("created_at", LocalDateTime.class)), order.id()).stream().findFirst().orElse(null);
        var now = LocalDateTime.now().withNano(0);
        String reason = reviewReason(order, intent, event, amount, now);
        boolean settles = reason == null;
        var result = new Result(settles ? "SETTLED" : "REVIEW", settles ? "MATCHED" : reason);
        try {
            jdbc.update("""
                    INSERT INTO yshop_store_guest_vietqr_event
                        (reference, order_id, shop_id, order_code, provider_link_id, receiver,
                         amount, currency, event_hash, outcome, reason, received_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, event.reference(), intentOrder, order == null ? null : order.shopId(), orderCode,
                    event.linkId(), event.receiver(), amount, event.currency(), hash,
                    result.outcome(), result.reason(), now);
        } catch (DuplicateKeyException duplicate) {
            return findReplay(event.reference(), hash, true);
        }
        if (settles) {
            jdbc.update("""
                    UPDATE yshop_store_order
                    SET paid=1, pay_type='vietqr_simulated', pay_time=?, update_time=?
                    WHERE id=?
                    """, now, now, order.id());
            jdbc.update("""
                    UPDATE yshop_store_guest_vietqr_intent SET status='SETTLED' WHERE order_id=?
                    """, order.id());
        }
        return result;
    }

    private Result findReplay(String reference, String hash, boolean lock) {
        String sql = "SELECT event_hash, outcome, reason FROM yshop_store_guest_vietqr_event WHERE reference=?";
        return jdbc.query(lock ? sql + " FOR UPDATE" : sql, (rs, row) -> {
            if (!hash.equals(rs.getString("event_hash"))) {
                throw exception(REFERENCE_CONFLICT);
            }
            return new Result(rs.getString("outcome"), rs.getString("reason"));
        }, reference).stream().findFirst().orElse(null);
    }

    private Order lockOrder(long id) {
        var order = jdbc.query("""
                SELECT id, shop_id, paid, status, pay_price, refund_status, guest_table_id IS NULL AS delivery
                FROM yshop_store_order WHERE id=? AND uid=0
                  AND (guest_table_id IS NOT NULL OR order_type='takeout')
                  AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """, (rs, row) -> new Order(rs.getLong("id"), rs.getLong("shop_id"), rs.getBoolean("paid"),
                rs.getInt("status"), rs.getBigDecimal("pay_price"), rs.getInt("refund_status"), rs.getBoolean("delivery")),
                id).stream().findFirst().orElse(null);
        if (order == null || !order.delivery()) {
            return order;
        }
        // Table settlements never reference the delivery migration. Only actual delivery intents
        // reach this check, after taking the order lock shared by both settlement methods.
        return jdbc.queryForList("""
                SELECT id FROM yshop_store_order WHERE id=? AND guest_delivery_request_key IS NOT NULL
                """, Long.class, id).isEmpty() ? null : order;
    }

    private static String reviewReason(Order order, Intent intent, Event event,
                                       BigDecimal amount, LocalDateTime now) {
        if (intent == null) return "ORDER_NOT_FOUND";
        if (!intent.linkId().equals(event.linkId())) return "LINK_MISMATCH";
        if (intent.shopId() != order.shopId() || !event.receiver().equals("SIM-SHOP-" + intent.shopId())) {
            return "RECEIVER_MISMATCH";
        }
        if (!"VND".equals(event.currency())) return "CURRENCY_MISMATCH";
        if (amount.compareTo(intent.amount()) != 0 || amount.compareTo(order.due()) != 0) return "AMOUNT_MISMATCH";
        if (order.status() < 0 || order.refundStatus() != 0) return "ORDER_CLOSED";
        if (order.paid() || !"PENDING".equals(intent.status())) return "ALREADY_PAID";
        if (!now.isBefore(intent.createdAt().plusMinutes(15))) return "EXPIRED";
        return null;
    }

    private Event parse(byte[] body) {
        try {
            Event event = json.readValue(body, Event.class);
            if (event == null || !matches(CODE, event.orderCode()) || !matches(IDENTITY, event.linkId())
                    || !matches(REFERENCE, event.reference()) || !matches(IDENTITY, event.receiver())
                    || !matches(AMOUNT, event.amount()) || !matches(CURRENCY, event.currency())) {
                throw exception(INVALID_EVENT);
            }
            return event;
        } catch (IOException error) {
            throw exception(INVALID_EVENT);
        }
    }

    private static byte[] sign(byte[] body, byte[] key) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(body);
        } catch (GeneralSecurityException error) {
            throw new IllegalStateException("HMAC unavailable", error);
        }
    }

    private static boolean matches(Pattern pattern, String value) {
        return value != null && pattern.matcher(value).matches();
    }

    private record Order(long id, long shopId, boolean paid, int status, BigDecimal due, int refundStatus,
                         boolean delivery) {}
    private record Intent(long shopId, String linkId, BigDecimal amount, String status, LocalDateTime createdAt) {}
    private record Event(String orderCode, String linkId, String reference, String receiver, String amount,
                         String currency) {}
    public record Result(String outcome, String reason) {}
}
