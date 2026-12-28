package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.OrderPayments.Line;
import co.yixiang.yshop.module.order.service.storeorder.OrderPayments.Part;
import co.yixiang.yshop.module.order.service.storeorder.OrderPayments.PaidLine;
import co.yixiang.yshop.module.order.service.storeorder.OrderPayments.Payment;
import co.yixiang.yshop.module.store.config.ShopIds;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.paymentStatus;

/**
 * Tách tiền: khách trả cho một số ly của đơn, mỗi lần thu là một giao dịch có phương thức và bút toán riêng.
 * Phần còn lại thu bằng nút thu tiền thông thường hoặc thu chung cả bàn, xem {@link GuestDeskCash}.
 */
@Service
public class SplitPaymentService {
    private static final ErrorCode DISABLED = new ErrorCode(403, "Chi nhánh chưa bật tách tiền. Vẫn thu được phần còn lại của đơn.");
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn.");
    private static final ErrorCode CLOSED = new ErrorCode(409, "Đơn đã hủy nên không thu thêm được.");
    private static final ErrorCode PAID = new ErrorCode(409, "Đơn này đã thu đủ tiền.");
    private static final ErrorCode UNSPLITTABLE = new ErrorCode(409, "Tiền món của đơn không khớp số phải trả nên không tách được. Hãy thu cả đơn.");
    private static final ErrorCode LINE_UNAVAILABLE = new ErrorCode(400, "Món được chọn không nằm trong đơn.");
    private static final ErrorCode TOO_MANY = new ErrorCode(409, "{} chỉ còn {} ly chưa trả. Vui lòng tải lại đơn.");
    private static final ErrorCode AMOUNT_CHANGED = new ErrorCode(409, "Số tiền phần này là {} ₫. Vui lòng tải lại đơn rồi thu lại.");
    private static final ErrorCode COLLECTED_CHANGED = new ErrorCode(409, "Đơn này đã thu {} ₫, khác số trên màn hình. Kiểm tra các lần đã thu rồi thu lại.");
    private static final ErrorCode NOTHING_DUE = new ErrorCode(400, "Phần này không có tiền phải thu. Hãy chọn thêm món.");
    private static final ErrorCode TENDERED_SHORT = new ErrorCode(400, "Số tiền khách đưa chưa đủ.");
    private static final ErrorCode REQUEST_CHANGED = new ErrorCode(409, "Mã yêu cầu đã được dùng cho một lần thu khác.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final GuestDeskCash cash;
    private final OrderPayments payments;
    private final ShopIds enabledShops;

    public SplitPaymentService(JdbcTemplate jdbc, GuestDeskOrderQuery guestOrders, GuestDeskCash cash, OrderPayments payments,
                               @Value("${YSHOP_SPLIT_PAYMENT_SHOP_IDS:}") String enabledShops) {
        this.jdbc = jdbc;
        this.guestOrders = guestOrders;
        this.cash = cash;
        this.payments = payments;
        this.enabledShops = ShopIds.parse("YSHOP_SPLIT_PAYMENT_SHOP_IDS", enabledShops);
    }

    /** Các chi nhánh đã bật tách tiền mà nhân viên này được giao. */
    public List<GuestDeskOrderQuery.ShopChoice> shops() {
        return guestOrders.shops().stream().filter(shop -> enabledShops.contains(shop.id())).toList();
    }

    /** Số ly đã trả của từng dòng và các lần đã thu. Xem được cả khi đã tắt tách tiền. */
    @Transactional(readOnly = true)
    public Detail detail(Long orderId, Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        var order = jdbc.query("""
                SELECT order_id, number_id, pay_price, collected_price, paid, status, refund_status
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0 AND %s AND currency='VND' AND COALESCE(is_system_del,0)=0
                """.formatted(GuestOrderScope.DESK), (rs, row) -> {
            var collected = rs.getBigDecimal("collected_price");
            boolean paid = rs.getBoolean("paid");
            var total = rs.getBigDecimal("pay_price");
            var received = collected != null ? collected : paid ? total : BigDecimal.ZERO;
            return new Header(rs.getString("order_id"), rs.getLong("number_id"), total, received,
                    paymentStatus(paid, rs.getInt("refund_status"), collected != null),
                    !paid && rs.getInt("status") >= 0 && rs.getInt("refund_status") == 0);
        }, orderId, shopId).stream().findFirst().orElseThrow(() -> exception(ORDER_UNAVAILABLE));
        var lines = payments.lines(orderId);
        long gross = gross(lines);
        long total = order.total().longValueExact();
        var paid = payments.list(orderId);
        // Đã có lần thu theo số tiền thì không biết khách trả cho ly nào, nên chỉ thu nốt phần còn lại.
        boolean byItems = paid.stream().noneMatch(payment -> payment.lines().isEmpty());
        return new Detail(orderId, order.orderId(), order.numberId(), order.paymentStatus(), Long.toString(gross),
                Long.toString(Math.max(0, gross - total)), Long.toString(total), money(order.collected()),
                money(order.total().subtract(order.collected())),
                order.open() && byItems && gross >= total && enabledShops.contains(shopId),
                lines.stream().map(line -> new DetailLine(line.id(), line.name(), line.options(), line.note(),
                        Long.toString(line.price()), line.quantity(), line.paid())).toList(),
                paid.stream().map(SplitPaymentService::view).toList());
    }

    /**
     * Thu tiền cho số ly được chọn. {@code amount} và {@code seenCollected} là số cần thu và số đã thu nhân viên đang thấy.
     * Đơn vừa được thu thêm thì từ chối, kể cả lần thu trước đã ghi nhưng màn hình không nhận được kết quả.
     * Gửi lại cùng {@code requestId} trả kết quả cũ.
     */
    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót phần người khác vừa thu.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Collected collect(Long orderId, Long requestedShop, List<Choice> choices, String amount, String seenCollected,
                             String tendered, PayTypeEnum method, String requestId) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        var quantities = choices.stream().collect(Collectors.toMap(Choice::lineId, Choice::quantity, Math::addExact, TreeMap::new));
        var received = new BigDecimal(amount);
        var handed = tendered == null || method != PayTypeEnum.CASH ? null : new BigDecimal(tendered);
        String key = DigestUtil.sha256Hex(requestId);
        String hash = DigestUtil.sha256Hex(JsonUtils.toJsonString(
                List.of(quantities, amount, seenCollected, handed == null ? "" : tendered, method.getValue())));

        var order = cash.lock(orderId, shopId, GuestOrderScope.DESK);
        if (order == null) {
            throw exception(ORDER_UNAVAILABLE);
        }
        var saved = collected(order, key, hash);
        if (saved != null) {
            return saved;
        }
        if (!enabledShops.contains(shopId)) {
            throw exception(DISABLED);
        }
        if (order.closed()) {
            throw exception(CLOSED);
        }
        if (order.paid()) {
            throw exception(PAID);
        }

        if (order.collectedAmount().compareTo(new BigDecimal(seenCollected)) != 0) {
            throw exception(COLLECTED_CHANGED, money(order.collectedAmount()));
        }
        var part = part(order, quantities, key, hash);
        if (part.amount().signum() == 0) {
            throw exception(NOTHING_DUE);
        }
        if (part.amount().compareTo(received) != 0) {
            throw exception(AMOUNT_CHANGED, money(part.amount()));
        }
        if (handed != null && handed.compareTo(received) < 0) {
            throw exception(TENDERED_SHORT);
        }
        cash.capturePart(order, shopId, actorId, part, handed, method, LocalDateTime.now().withNano(0));
        return collected(order, key, hash);
    }

    private Part part(GuestDeskCash.DueOrder order, Map<Long, Integer> quantities, String key, String hash) {
        var lines = payments.lines(order.id()).stream().collect(Collectors.toMap(Line::id, Function.identity()));
        long gross = gross(lines.values());
        long before = lines.values().stream().mapToLong(line -> line.price() * line.paid()).sum();
        long discount = gross - order.total().longValueExact();
        // Các lần thu trước phải khớp số ly đã trả. Lệch thì dừng lại thay vì chia tiếp trên số sai.
        if (discount < 0 || SplitAllocation.due(discount, gross, 0, before) != order.collectedAmount().longValueExact()) {
            throw exception(UNSPLITTABLE);
        }
        long items = 0;
        for (var choice : quantities.entrySet()) {
            var line = lines.get(choice.getKey());
            if (line == null) {
                throw exception(LINE_UNAVAILABLE);
            }
            if (choice.getValue() > line.unpaid()) {
                throw exception(TOO_MANY, line.name(), line.unpaid());
            }
            items += line.price() * choice.getValue();
        }
        return new Part(quantities, BigDecimal.valueOf(items),
                BigDecimal.valueOf(SplitAllocation.due(discount, gross, before, items)), key, hash);
    }

    /** Kết quả ngay sau lần thu đó, kể cả khi về sau đơn đã thu thêm hoặc đã hủy. */
    private Collected collected(GuestDeskCash.DueOrder order, String key, String hash) {
        var total = BigDecimal.ZERO;
        for (var payment : payments.list(order.id())) {
            total = total.add(payment.amount());
            if (key.equals(payment.requestKey())) {
                if (!hash.equals(payment.requestHash())) {
                    throw exception(REQUEST_CHANGED);
                }
                var remaining = order.total().subtract(total);
                return new Collected(order.id(), paymentStatus(remaining.signum() == 0, 0, true), money(total),
                        money(remaining), view(payment));
            }
        }
        return null;
    }

    private static long gross(Iterable<Line> lines) {
        long gross = 0;
        for (var line : lines) {
            gross += line.price() * line.quantity();
        }
        return gross;
    }

    static PaymentView view(Payment payment) {
        return new PaymentView(payment.seq(), payment.method(), money(payment.items()), money(payment.discount()),
                money(payment.amount()), money(payment.tendered()),
                payment.tendered() == null ? null : money(payment.tendered().subtract(payment.amount())),
                payment.cashier(), payment.paidAt(), payment.lines());
    }

    private static String money(BigDecimal value) {
        return value == null ? null : value.toBigIntegerExact().toString();
    }

    private record Header(String orderId, Long numberId, BigDecimal total, BigDecimal collected, String paymentStatus,
                          boolean open) {}

    /** Số ly khách này trả ở một dòng món. */
    public record Choice(Long lineId, Integer quantity) {}

    /** {@code splittable} là còn tách được: chi nhánh đã bật, đơn chưa hủy và chưa thu đủ. */
    public record Detail(Long id, String orderId, Long numberId, String paymentStatus, String subtotal, String discount,
                         String total, String collected, String remaining, boolean splittable, List<DetailLine> lines,
                         List<PaymentView> payments) {}

    public record DetailLine(Long id, String name, List<String> options, String note, String unitPrice, int quantity,
                             int paidQuantity) {}

    /** {@code amount} bằng {@code subtotal} trừ {@code discount}. {@code tendered} và {@code change} chỉ có khi trả tiền mặt. */
    public record PaymentView(int seq, String paymentMethod, String subtotal, String discount, String amount, String tendered,
                              String change, String cashier, LocalDateTime paidAt, List<PaidLine> items) {}

    public record Collected(Long id, String paymentStatus, String collected, String remaining, PaymentView payment) {}
}
