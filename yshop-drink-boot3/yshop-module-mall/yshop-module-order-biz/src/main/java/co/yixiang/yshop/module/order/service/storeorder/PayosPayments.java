package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskCash.DueOrder;
import co.yixiang.yshop.module.order.service.storeorder.PayosChannels.Channel;
import co.yixiang.yshop.module.order.service.storeorder.PayosClient.Payment;
import co.yixiang.yshop.module.order.service.storeorder.PayosClient.PayosException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/**
 * VietQR động qua payOS. Tạo mã cho đúng số tiền của đơn, và ghi vào sổ khi ngân hàng báo tiền về.
 * Thông báo của payOS và lần máy chủ tự hỏi lại đều đi qua {@link #settle}, nên mỗi giao dịch chỉ ghi một lần.
 */
@Slf4j
@Service
public class PayosPayments {
    private static final ErrorCode UNAVAILABLE = new ErrorCode(409, "Đơn hàng không còn chờ thanh toán VietQR.");
    private static final ErrorCode NOT_FOUND = new ErrorCode(404, "Không tìm thấy đơn hàng.");
    private static final ErrorCode BUSY = new ErrorCode(409, "Đang tạo mã VietQR cho đơn này. Vui lòng thử lại sau vài giây.");
    private static final ErrorCode PROVIDER_DOWN = new ErrorCode(503, "Chưa tạo được mã VietQR. Vui lòng thử lại hoặc trả tại quầy.");
    private static final Duration LIFETIME = Duration.ofMinutes(15);
    /** Mã sắp hết hạn thì tạo mã mới, để khách còn đủ thời gian mở ứng dụng ngân hàng. */
    private static final Duration MIN_LEFT = Duration.ofMinutes(2);
    /** Lần gọi payOS lâu nhất là 12 giây, xem PayosClient. Quá mức này thì lần tạo trước coi như hỏng. */
    private static final Duration CREATING_LIMIT = Duration.ofSeconds(20);
    private static final Duration CHECK_EVERY = Duration.ofMinutes(1);
    /** Mã đã trả, đã hủy hoặc hết hạn vẫn được hỏi thưa hơn, vì ngân hàng có thể báo muộn hoặc khách chuyển hai lần. */
    private static final Duration CHECK_LATE = Duration.ofMinutes(15);
    private static final Duration CHECK_AFTER_EXPIRY = Duration.ofHours(1);
    private static final Duration GIVE_UP = Duration.ofDays(7);
    /** Lỗi liên tiếp chừng này lần, khoảng 15 phút, thì báo cho quầy. */
    private static final int WARN_AFTER = 4;
    private static final Pattern PLAIN = Pattern.compile("[\\x21-\\x7e]{1,96}");
    private static final String PROVIDER = "PAYOS";
    private static final RowMapper<Link> LINK = (rs, row) -> new Link(rs.getLong("order_code"), rs.getLong("order_id"),
            rs.getLong("shop_id"), rs.getBigDecimal("amount"), rs.getString("status"), rs.getString("link_id"),
            rs.getString("account_number"), rs.getString("qr_code"), rs.getString("checkout_url"),
            rs.getObject("created_at", LocalDateTime.class), rs.getObject("expires_at", LocalDateTime.class));

    private final JdbcTemplate jdbc;
    private final PayosChannels channels;
    private final PayosClient client;
    private final GuestDeskCash cash;
    private final GuestDeskOrderQuery guestOrders;
    private final TransactionTemplate transactions;
    private final SecureRandom random = new SecureRandom();

    public PayosPayments(JdbcTemplate jdbc, PayosChannels channels, PayosClient client, GuestDeskCash cash,
                         GuestDeskOrderQuery guestOrders, PlatformTransactionManager manager) {
        this.jdbc = jdbc;
        this.channels = channels;
        this.client = client;
        this.cash = cash;
        this.guestOrders = guestOrders;
        this.transactions = new TransactionTemplate(manager);
        // Các lần đọc sau khóa phải thấy khoản người khác vừa ghi.
        this.transactions.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /** Mã VietQR đang dùng được của đơn khách tự gọi, tạo mới khi chưa có. {@code requestKey} là khóa biên nhận của khách. */
    public Link request(String orderId, String requestKey) {
        var prepared = transactions.execute(status -> prepare(orderId, requestKey));
        if ("PENDING".equals(prepared.status())) {
            return prepared;
        }
        long orderCode = prepared.orderCode();
        try {
            var created = client.create(channels.of(prepared.shopId()), orderCode, prepared.amount().longValueExact(),
                    description(prepared.orderId()), prepared.expiresAt().atZone(ZoneId.systemDefault()).toEpochSecond());
            jdbc.update("""
                    UPDATE yshop_store_payos_link SET status='PENDING', link_id=?, account_number=?, qr_code=?, checkout_url=?
                    WHERE order_code=? AND status='CREATING'
                    """, created.linkId(), created.accountNumber(), created.qrCode(), created.checkoutUrl(), orderCode);
            return find(orderCode);
        } catch (PayosException failure) {
            // Khách chưa thấy mã này nên bỏ hẳn. Nếu payOS đã tạo thì mã đó tự hết hạn, tiền lỡ tới vẫn tra ra đơn.
            log.warn("Không tạo được mã payOS {} cho đơn {}: {}", orderCode, prepared.orderId(), failure.getMessage());
            close(orderCode);
            throw exception(PROVIDER_DOWN);
        }
    }

    private Link prepare(String orderId, String requestKey) {
        var order = jdbc.query("""
                SELECT id, shop_id, pay_price, paid, status, refund_status, collected_price FROM yshop_store_order
                WHERE order_id=? AND uid=0 AND %s AND guest_request_key=? AND currency='VND' AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(GuestOrderScope.QR), (rs, row) -> new Target(rs.getLong("id"), rs.getLong("shop_id"),
                rs.getBigDecimal("pay_price"), !rs.getBoolean("paid") && rs.getInt("status") >= 0 && rs.getInt("refund_status") == 0
                // Đơn đã thu một phần thì mã cho cả đơn sẽ thu thừa.
                && rs.getBigDecimal("collected_price") == null), orderId, requestKey)
                .stream().findFirst().orElseThrow(() -> exception(NOT_FOUND));
        if (!order.payable() || order.amount().signum() <= 0 || channels.of(order.shopId()) == null) {
            throw exception(UNAVAILABLE);
        }
        var now = now();
        var latest = jdbc.query("SELECT * FROM yshop_store_payos_link WHERE order_id=? AND status IN ('PENDING','CREATING')"
                + " ORDER BY created_at DESC, order_code DESC LIMIT 1", LINK, order.id()).stream().findFirst().orElse(null);
        if (latest != null && "PENDING".equals(latest.status()) && latest.expiresAt().isAfter(now.plus(MIN_LEFT))
                && latest.amount().compareTo(order.amount()) == 0) {
            return latest;
        }
        if (latest != null && "CREATING".equals(latest.status()) && latest.createdAt().isAfter(now.minus(CREATING_LIMIT))) {
            throw exception(BUSY);
        }
        // Mười lăm chữ số, trong giới hạn số nguyên của payOS. Số ngẫu nhiên không trùng giữa các lần cài dùng chung kênh.
        long orderCode = 100_000_000_000_000L + random.nextLong(900_000_000_000_000L);
        jdbc.update("""
                INSERT INTO yshop_store_payos_link (order_code, order_id, shop_id, amount, created_at, expires_at, next_check_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, orderCode, order.id(), order.shopId(), order.amount().setScale(0), now, now.plus(LIFETIME), now.plus(CHECK_EVERY));
        return find(orderCode);
    }

    /**
     * Ghi một giao dịch ngân hàng, đúng một lần. Khớp đơn đang chờ thì đơn thành đã thu và vào sổ chuyển khoản của ca đang mở.
     * Không khớp thì giữ lại cho quầy kiểm tra, không đổi đơn. Mã đã hết hạn hoặc đã hủy vẫn nhận nếu đơn còn chờ thu,
     * vì tiền đã vào tài khoản của quán.
     */
    Outcome settle(Channel channel, Payment payment) {
        return transactions.execute(status -> {
            var found = find(payment.orderCode());
            var link = found != null && channel.shops().contains(found.shopId()) ? found : null;
            // Khóa đơn trước, cùng thứ tự với thu tại quầy, tách tiền và hủy đơn.
            var order = link == null ? null : cash.lock(link.orderId(), link.shopId(), GuestOrderScope.DESK);
            String reference = PLAIN.matcher(payment.reference()).matches() ? payment.reference()
                    : "H-" + DigestUtil.sha256Hex(payment.reference());
            String hash = DigestUtil.sha256Hex(payment.orderCode() + "\n" + payment.amount() + "\n" + payment.currency());
            var saved = recorded(payment.linkId(), reference, hash);
            if (saved != null) {
                return saved;
            }
            String reason = reviewReason(link, order, payment);
            var outcome = new Outcome(reason == null ? "SETTLED" : "REVIEW", reason == null ? "MATCHED" : reason);
            var now = now();
            Long shopId = link == null ? channel.shops().get(0) : (Long) link.shopId();
            String receiver = payment.accountNumber().replaceAll("[^\\x21-\\x7e]", "");
            try {
                jdbc.update("""
                        INSERT INTO yshop_store_guest_vietqr_event
                            (provider, reference_scope, reference, order_id, shop_id, order_code, provider_link_id, receiver,
                             amount, currency, event_hash, outcome, reason, received_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, PROVIDER, payment.linkId(), reference, order == null ? null : order.id(), shopId, payment.orderCode(),
                        payment.linkId(), receiver.substring(0, Math.min(64, receiver.length())), payment.amount(),
                        "VND".equals(payment.currency()) ? "VND" : "XXX", hash, outcome.outcome(), outcome.reason(), now);
            } catch (DuplicateKeyException duplicate) {
                return recorded(payment.linkId(), reference, hash);
            }
            if (reason == null) {
                cash.captureAutomatic(order, link.shopId(), now);
                jdbc.update("UPDATE yshop_store_payos_link SET status='PAID' WHERE order_code=?", link.orderCode());
            } else {
                log.warn("Giao dịch payOS {} của mã {} cần kiểm tra: {}", reference, payment.orderCode(), reason);
            }
            return outcome;
        });
    }

    private static String reviewReason(Link link, DueOrder order, Payment payment) {
        if (link == null || order == null) return "ORDER_NOT_FOUND";
        // Mã chưa nhận được phản hồi lúc tạo thì chưa có link_id và tài khoản. Số order_code ngẫu nhiên đã đủ nhận ra đơn.
        if (link.linkId() != null && !link.linkId().equals(payment.linkId())) return "LINK_MISMATCH";
        if (link.accountNumber() != null && !link.accountNumber().equals(payment.accountNumber())
                && !link.accountNumber().equals(payment.virtualAccountNumber())) return "RECEIVER_MISMATCH";
        if (!"VND".equals(payment.currency())) return "CURRENCY_MISMATCH";
        if (order.closed()) return "ORDER_CLOSED";
        if (order.paid()) return "ALREADY_PAID";
        // Quầy đã thu một phần nên khoản cho cả đơn là thu thừa.
        if (order.split()) return "PARTIALLY_PAID";
        var amount = BigDecimal.valueOf(payment.amount());
        if (amount.compareTo(link.amount()) != 0 || amount.compareTo(order.due()) != 0) return "AMOUNT_MISMATCH";
        return null;
    }

    private Outcome recorded(String linkId, String reference, String hash) {
        return jdbc.query("""
                SELECT event_hash, outcome, reason FROM yshop_store_guest_vietqr_event
                WHERE provider=? AND reference_scope=? AND reference=?
                """, (rs, row) -> {
            if (!hash.equals(rs.getString("event_hash"))) {
                log.error("payOS báo lại giao dịch {} của {} với số tiền hoặc đơn khác. Giữ lần ghi đầu.", reference, linkId);
            }
            return new Outcome(rs.getString("outcome"), rs.getString("reason"));
        }, PROVIDER, linkId, reference).stream().findFirst().orElse(null);
    }

    /**
     * Hỏi lại payOS các mã tới hạn, và hủy mã của đơn đã thu tại quầy hoặc đã hủy. Chỉ ngừng theo dõi một mã sau khi payOS
     * đã trả lời hợp lệ lúc hết thời gian chờ, để máy chủ tắt vài ngày cũng không bỏ sót tiền.
     */
    void check(int limit) {
        var now = now();
        // Tìm trước rồi đóng từng mã theo khóa chính. Cập nhật thẳng theo trạng thái sẽ khóa cả mã khách đang lấy và khóa chéo với lượt đó.
        jdbc.queryForList("SELECT order_code FROM yshop_store_payos_link WHERE status='CREATING' AND created_at<?", Long.class,
                now.minusHours(1)).forEach(orderCode -> jdbc.update("""
                UPDATE yshop_store_payos_link SET status='CLOSED', next_check_at=NULL WHERE order_code=? AND status='CREATING'
                """, orderCode));
        String obsolete = "(o.id IS NULL OR o.paid=1 OR o.status<0 OR o.collected_price IS NOT NULL)";
        var due = jdbc.query("""
                SELECT l.*, (l.status='PENDING' AND %1$s) AS obsolete
                FROM yshop_store_payos_link l LEFT JOIN yshop_store_order o ON o.id=l.order_id
                WHERE l.status<>'CREATING' AND (l.next_check_at<=? OR l.status='PENDING' AND l.cancel_tried=0 AND %1$s)
                ORDER BY l.next_check_at LIMIT ?
                """.formatted(obsolete), (rs, row) -> Map.entry(LINK.mapRow(rs, row), rs.getBoolean("obsolete")), now, limit);
        for (var entry : due) {
            var link = entry.getKey();
            try {
                boolean open = check(link, entry.getValue());
                var end = link.expiresAt().plus(CHECK_AFTER_EXPIRY);
                var next = now.plus(open && !now.isAfter(link.expiresAt()) ? CHECK_EVERY : CHECK_LATE);
                jdbc.update("""
                        UPDATE yshop_store_payos_link SET next_check_at=?, failed_checks=0, status=IF(status='PENDING' AND ?, 'CLOSED', status)
                        WHERE order_code=?
                        """, !now.isBefore(end) ? null : next.isAfter(end) ? end : next, !open || !now.isBefore(end), link.orderCode());
            } catch (RuntimeException failure) {
                failed(link, now, failure);
                if (failure instanceof PayosException payos && payos.unreachable) {
                    return; // payOS đang hỏng: để lượt sau, không chờ hết hạn từng mã
                }
            }
        }
    }

    /** Lỗi thì giãn dần tới mỗi giờ một lần. Quá {@link #GIVE_UP} mới thôi, trong lúc đó quầy thấy ở {@link #unverified}. */
    private void failed(Link link, LocalDateTime now, RuntimeException failure) {
        boolean stop = now.isAfter(link.expiresAt().plus(GIVE_UP));
        if (stop) {
            log.error("Ngừng hỏi mã payOS {} của đơn {} sau nhiều ngày lỗi: {}", link.orderCode(), link.orderId(), failure.toString());
        } else {
            log.warn("Chưa kiểm tra được mã payOS {}: {}", link.orderCode(), failure.toString());
        }
        int minutes = jdbc.queryForObject("SELECT LEAST(60, POW(2, LEAST(failed_checks, 6))) FROM yshop_store_payos_link WHERE order_code=?",
                Integer.class, link.orderCode());
        jdbc.update("UPDATE yshop_store_payos_link SET next_check_at=?, failed_checks=failed_checks+1 WHERE order_code=?",
                stop ? null : now.plusMinutes(minutes), link.orderCode());
    }

    /** Trả về true khi khách còn chuyển được vào mã này. */
    private boolean check(Link link, boolean obsolete) {
        var channel = channels.of(link.shopId());
        if (channel == null) {
            throw new PayosException("chi nhánh không còn kênh payOS");
        }
        if (obsolete) {
            jdbc.update("UPDATE yshop_store_payos_link SET cancel_tried=1 WHERE order_code=?", link.orderCode());
            try {
                client.cancel(channel, link.orderCode());
            } catch (PayosException failure) {
                if (failure.unreachable) {
                    throw failure;
                }
                log.info("payOS không hủy được mã {}: {}", link.orderCode(), failure.getMessage());
            }
        }
        // Luôn đọc lại sau khi hủy, vì tiền có thể vừa vào trước đó.
        var latest = client.link(channel, link.orderCode());
        RuntimeException unread = null;
        for (var transaction : latest.transactions()) {
            try {
                settle(channel, Payment.of(link.orderCode(), latest.linkId(), "VND", transaction));
            } catch (RuntimeException failure) {
                unread = failure; // ghi nốt các giao dịch khác rồi mới báo lỗi
            }
        }
        if (unread != null) {
            throw unread;
        }
        if ("PAID".equals(latest.status()) && latest.transactions().isEmpty()) {
            throw new PayosException("payOS báo đã trả nhưng chưa có giao dịch");
        }
        return List.of("PENDING", "PROCESSING", "UNDERPAID").contains(latest.status());
    }

    /** Có thông báo ký đúng nhưng nội dung không đọc được: hỏi lại payOS ngay thay vì tin thông báo đó. */
    void recheck(Channel channel, long orderCode) {
        var link = find(orderCode);
        if (link != null && channel.shops().contains(link.shopId())) {
            jdbc.update("UPDATE yshop_store_payos_link SET next_check_at=? WHERE order_code=? AND status<>'CREATING'", now(), orderCode);
        }
    }

    /** Các mã mãi chưa hỏi được payOS, để quầy tự tìm khoản đó trong ứng dụng ngân hàng. */
    public List<Unverified> unverified(Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        return jdbc.query("""
                SELECT l.order_code, l.amount, l.created_at, o.number_id FROM yshop_store_payos_link l
                LEFT JOIN yshop_store_order o ON o.id=l.order_id
                WHERE l.shop_id=? AND l.next_check_at IS NOT NULL AND l.failed_checks>=? ORDER BY l.created_at DESC LIMIT 20
                """, (rs, row) -> new Unverified(rs.getString("order_code"), rs.getObject("number_id", Long.class),
                rs.getBigDecimal("amount").toBigIntegerExact().toString(), rs.getObject("created_at", LocalDateTime.class)),
                shopId, WARN_AFTER);
    }

    private void close(long orderCode) {
        jdbc.update("UPDATE yshop_store_payos_link SET status='CLOSED', next_check_at=NULL WHERE order_code=? AND status='CREATING'", orderCode);
    }

    private Link find(long orderCode) {
        return jdbc.query("SELECT * FROM yshop_store_payos_link WHERE order_code=?", LINK, orderCode).stream().findFirst().orElse(null);
    }

    /** Hiện trong nội dung chuyển khoản. Tài khoản chưa liên kết với payOS chỉ nhận tối đa 9 ký tự. */
    private String description(long orderId) {
        String text = "DH" + jdbc.queryForObject("SELECT number_id FROM yshop_store_order WHERE id=?", Long.class, orderId);
        return text.substring(0, Math.min(9, text.length()));
    }

    private static LocalDateTime now() {
        return LocalDateTime.now().withNano(0);
    }

    private record Target(long id, long shopId, BigDecimal amount, boolean payable) {}

    public record Link(long orderCode, long orderId, long shopId, BigDecimal amount, String status, String linkId,
                       String accountNumber, String qrCode, String checkoutUrl, LocalDateTime createdAt, LocalDateTime expiresAt) {}

    record Outcome(String outcome, String reason) {}

    /** {@code orderNumber} là số gọi món. */
    public record Unverified(String orderCode, Long orderNumber, String amount, LocalDateTime createdAt) {}
}
