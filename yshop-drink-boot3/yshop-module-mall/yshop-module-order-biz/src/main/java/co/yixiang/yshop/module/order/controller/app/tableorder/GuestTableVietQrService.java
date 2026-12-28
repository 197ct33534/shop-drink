package co.yixiang.yshop.module.order.controller.app.tableorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.module.order.service.storeorder.GuestOrderScope;
import co.yixiang.yshop.module.order.service.storeorder.PayosChannels;
import co.yixiang.yshop.module.order.service.storeorder.PayosPayments;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.regex.Pattern;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class GuestTableVietQrService {
    private static final String SIMULATED = "SIMULATED";
    private static final long MAX_ORDER_CODE = 9_007_199_254_740_991L;
    private static final Pattern ORDER_ID = Pattern.compile("[a-f0-9]{32}");
    private static final Pattern REQUEST_ID = Pattern.compile("[A-Za-z0-9_-]{22,64}");
    private static final ErrorCode DISABLED = new ErrorCode(403, "Chuyển khoản VietQR chưa được bật.");
    private static final ErrorCode NOT_FOUND = new ErrorCode(404, "Không tìm thấy đơn hàng.");
    private static final ErrorCode UNAVAILABLE = new ErrorCode(409, "Đơn hàng không còn chờ thanh toán VietQR.");

    private final JdbcTemplate jdbc;
    private final PayosChannels channels;
    private final PayosPayments payos;
    private final TransactionTemplate transactions;

    public PaymentRequest create(AppGuestTableOrderController.ReceiptRequest request) {
        requireIdentity(request);
        if (channels.enabled()) {
            // Không mở giao dịch ở đây, vì phải gọi payOS qua mạng.
            var link = payos.request(request.orderId(), DigestUtil.sha256Hex(request.requestId()));
            return new PaymentRequest(Long.toString(link.orderCode()), link.amount().toBigIntegerExact().toString(), "VND",
                    link.qrCode(), link.checkoutUrl(), "PENDING", false, link.expiresAt());
        }
        return transactions.execute(status -> simulate(request, false));
    }

    /** Giao hàng chỉ có chế độ mô phỏng. */
    public PaymentRequest createDelivery(AppGuestTableOrderController.ReceiptRequest request) {
        requireIdentity(request);
        return transactions.execute(status -> simulate(request, true));
    }

    private void requireIdentity(AppGuestTableOrderController.ReceiptRequest request) {
        if ("off".equals(channels.mode())) {
            throw exception(DISABLED);
        }
        if (request == null || request.orderId() == null || request.requestId() == null
                || !ORDER_ID.matcher(request.orderId()).matches() || !REQUEST_ID.matcher(request.requestId()).matches()) {
            throw exception(NOT_FOUND);
        }
    }

    private PaymentRequest simulate(AppGuestTableOrderController.ReceiptRequest request, boolean delivery) {
        if (!PayosChannels.SIMULATED.equals(channels.mode())) {
            throw exception(DISABLED);
        }
        String requestKey = DigestUtil.sha256Hex(request.requestId());
        String scope = delivery ? "order_type='takeout' AND guest_delivery_request_key=?"
                : GuestOrderScope.QR + " AND guest_request_key=?";
        var orders = jdbc.query("""
                SELECT id, shop_id, pay_price, paid, status, collected_price
                FROM yshop_store_order
                WHERE order_id=? AND uid=0
                  AND %s
                  AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(scope), (rs, row) -> new Order(rs.getLong("id"), rs.getLong("shop_id"),
                rs.getBigDecimal("pay_price"), rs.getBoolean("paid"), rs.getInt("status"),
                rs.getBigDecimal("collected_price") != null),
                request.orderId(), requestKey);
        if (orders.isEmpty()) {
            throw exception(NOT_FOUND);
        }
        var order = orders.get(0);
        // Đơn đã thu một phần thì mã cho cả đơn sẽ thu thừa.
        if (order.paid() || order.split() || order.status() < 0 || order.amount().signum() <= 0
                || order.id() <= 0 || order.id() > MAX_ORDER_CODE) {
            throw exception(UNAVAILABLE);
        }
        var intents = jdbc.query("""
                SELECT order_code, amount, provider, status
                FROM yshop_store_guest_vietqr_intent WHERE order_id=?
                """, (rs, row) -> new Intent(rs.getLong("order_code"), rs.getBigDecimal("amount"),
                rs.getString("provider"), rs.getString("status")), order.id());
        var intent = intents.isEmpty() ? createIntent(order) : intents.get(0);
        if (!SIMULATED.equals(intent.provider()) || !"PENDING".equals(intent.status())
                || intent.amount().compareTo(order.amount()) != 0) {
            throw exception(UNAVAILABLE);
        }
        String orderCode = Long.toString(intent.orderCode());
        String amount = intent.amount().toBigIntegerExact().toString();
        return new PaymentRequest(orderCode, amount, "VND",
                "SIMULATED:SHOP-DRINK:" + orderCode + ":" + amount, null, "PENDING", true, null);
    }

    private Intent createIntent(Order order) {
        // Deterministic for local testing only. A real payment channel requires its own allocation and adapter.
        var amount = order.amount().setScale(0);
        jdbc.update("""
                INSERT INTO yshop_store_guest_vietqr_intent
                    (order_id, shop_id, order_code, amount, provider, provider_link_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, order.id(), order.shopId(), order.id(), amount, SIMULATED, "SIM-" + order.id(),
                LocalDateTime.now());
        return new Intent(order.id(), amount, SIMULATED, "PENDING");
    }

    private record Order(long id, long shopId, BigDecimal amount, boolean paid, int status, boolean split) {}
    private record Intent(long orderCode, BigDecimal amount, String provider, String status) {}

    public record PaymentRequest(String orderCode, String amount, String currency, String qrCode,
                                 String checkoutUrl, String status, boolean simulated,
                                 @JsonInclude(JsonInclude.Include.NON_NULL) LocalDateTime expiresAt) {}
}
