package co.yixiang.yshop.module.order.service.storeorder;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.OrderPayments.Line;
import co.yixiang.yshop.module.order.service.storeorder.OrderPayments.PaidLine;
import co.yixiang.yshop.module.order.service.storeorder.OrderPayments.Payment;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.paymentStatus;
import static co.yixiang.yshop.module.order.controller.app.tableorder.GuestTableOrderService.preparationStatus;

/**
 * Hoàn tiền một số ly của đơn đã thu đủ. Đơn vẫn còn hiệu lực với các ly còn lại, còn hoàn hết thì dùng {@link GuestDeskCancellation}.
 * Đơn tách tiền hoàn theo từng lần thu, nên mỗi khách nhận lại đúng số đã trả cho ly đó, kể cả phần làm tròn của giảm giá.
 */
@Service
@RequiredArgsConstructor
public class PartialRefundService {
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn hoàn được tại quầy.");
    private static final ErrorCode NOT_REFUNDABLE = new ErrorCode(409, "Chỉ hoàn từng món khi đơn đã thu đủ tiền và chưa hủy.");
    private static final ErrorCode REASON_REQUIRED = new ErrorCode(400, "Vui lòng nhập lý do hoàn hợp lệ.");
    private static final ErrorCode SOURCE_UNAVAILABLE = new ErrorCode(400, "Chọn lần thu của khách được hoàn tiền.");
    private static final ErrorCode LINE_UNAVAILABLE = new ErrorCode(400, "Món được chọn không nằm trong phần khách đã trả.");
    private static final ErrorCode TOO_MANY = new ErrorCode(409, "{} chỉ còn {} ly hoàn được. Vui lòng tải lại đơn.");
    private static final ErrorCode WHOLE_ORDER = new ErrorCode(409, "Đây là toàn bộ món còn lại của đơn. Hãy dùng Hủy và hoàn tiền.");
    private static final ErrorCode NOTHING_TO_REFUND = new ErrorCode(400, "Phần này không có tiền để hoàn. Hãy chọn thêm món.");
    private static final ErrorCode AMOUNT_CHANGED = new ErrorCode(409, "Số tiền hoàn của phần này là {} ₫. Vui lòng tải lại đơn rồi làm lại.");
    private static final ErrorCode REFUNDED_CHANGED = new ErrorCode(409,
            "Đơn này đã hoàn {} ₫, khác số trên màn hình. Kiểm tra các lần đã hoàn trước khi trả thêm tiền.");
    private static final ErrorCode REQUEST_CHANGED = new ErrorCode(409, "Mã yêu cầu đã được dùng cho một lần hoàn khác.");
    private static final ErrorCode MISMATCH = new ErrorCode(409, "Sổ thu của đơn không khớp nên không hoàn từng món được. Hãy hủy và hoàn cả đơn.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final GuestDeskCash cash;
    private final OrderPayments payments;
    private final OrderStock stock;
    private final OpenShift openShift;
    private final GuestDeskLabelQueue labels;

    /** Các phần khách đã trả, số ly còn hoàn được và các lần đã hoàn. */
    @Transactional(readOnly = true)
    public Detail detail(Long orderId, Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        var header = jdbc.query("""
                SELECT order_id, number_id, pay_price, collected_price, refund_price, paid, status, refund_status, pay_type
                FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0 AND %s AND currency='VND' AND COALESCE(is_system_del,0)=0
                """.formatted(GuestOrderScope.DESK), (rs, row) -> new Header(rs.getString("order_id"), rs.getLong("number_id"),
                rs.getBigDecimal("pay_price"), rs.getBigDecimal("refund_price"), rs.getString("pay_type"),
                preparationStatus(rs.getInt("status")),
                paymentStatus(rs.getBoolean("paid"), rs.getInt("refund_status"), rs.getBigDecimal("collected_price") != null),
                rs.getBoolean("paid") && rs.getInt("status") >= 0 && rs.getInt("refund_status") == 0
                        && !PayTypeEnum.VIETQR_SIMULATED.getValue().equals(rs.getString("pay_type"))), orderId, shopId)
                .stream().findFirst().orElseThrow(() -> exception(ORDER_UNAVAILABLE));
        var refunds = refunds(orderId);
        var sources = header.refundable() ? sources(orderId, header.total(), header.payType(), refunds) : List.<Source>of();
        return new Detail(orderId, header.orderId(), header.numberId(), header.preparationStatus(), header.paymentStatus(),
                money(header.total()), money(header.refunded()),
                !sources.isEmpty() && sources.stream().allMatch(Source::consistent),
                sources.stream().map(PartialRefundService::view).toList(), refunds.stream().map(Refund::view).toList());
    }

    /**
     * Ghi nhận nhân viên đã trả tiền cho khách của một số ly. {@code seenRefunded} là tổng đã hoàn nhân viên đang thấy, để hai người
     * không cùng trả tiền cho một ly. Gửi lại cùng {@code requestId} trả kết quả cũ.
     */
    // READ_COMMITTED: kiểm tra vai trò đọc cơ sở dữ liệu trước khi khóa. Với mức mặc định, các lần đọc sau khóa
    // vẫn thấy dữ liệu từ lúc đó và bỏ sót khoản người khác vừa hoàn.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Refunded refund(Long orderId, Long requestedShop, Integer paymentSeq, List<Choice> choices, String amount,
                           String seenRefunded, PayTypeEnum method, String reason, String requestId) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        String text = reason.strip();
        if (text.isEmpty() || text.codePoints().anyMatch(Character::isISOControl)) {
            throw exception(REASON_REQUIRED);
        }
        var quantities = choices.stream().collect(Collectors.toMap(Choice::lineId, Choice::quantity, Math::addExact, TreeMap::new));
        String key = DigestUtil.sha256Hex(requestId);
        String hash = DigestUtil.sha256Hex(JsonUtils.toJsonString(
                List.of(paymentSeq == null ? 0 : paymentSeq, quantities, amount, seenRefunded, method.getValue(), text)));

        // Cùng khóa đơn với thu, hủy và đổi trạng thái pha chế.
        var order = cash.lock(orderId, shopId, GuestOrderScope.DESK);
        if (order == null) {
            throw exception(ORDER_UNAVAILABLE);
        }
        var refunds = refunds(orderId);
        var saved = saved(orderId, refunds, key, hash);
        if (saved != null) {
            return saved;
        }
        if (!order.paid() || order.closed()) {
            throw exception(NOT_REFUNDABLE);
        }
        var before = refunds.stream().map(Refund::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (before.compareTo(new BigDecimal(seenRefunded)) != 0) {
            throw exception(REFUNDED_CHANGED, money(before));
        }

        var sources = sources(orderId, order.total(), null, refunds);
        var source = sources.stream().filter(item -> Objects.equals(item.paymentSeq(), paymentSeq)).findFirst()
                .orElseThrow(() -> exception(SOURCE_UNAVAILABLE));
        long items = pick(source, quantities);
        int left = sources.stream().flatMap(item -> item.lines().stream()).mapToInt(SourceLine::left).sum();
        if (quantities.values().stream().mapToInt(Integer::intValue).sum() == left) {
            throw exception(WHOLE_ORDER);
        }
        if (!source.consistent()) {
            throw exception(MISMATCH);
        }
        var due = BigDecimal.valueOf(SplitAllocation.due(source.discount(), source.subtotal(), source.returnedItems(), items));
        if (due.signum() == 0) {
            throw exception(NOTHING_TO_REFUND);
        }
        if (due.compareTo(new BigDecimal(amount)) != 0) {
            throw exception(AMOUNT_CHANGED, money(due));
        }
        // Chốt chặn cuối: tổng hoàn trong sổ không bao giờ vượt tổng đã thu trong sổ.
        var held = jdbc.queryForObject("""
                SELECT COALESCE(SUM(IF(event_type='CAPTURE', CAST(amount AS SIGNED), -CAST(amount AS SIGNED))),0)
                FROM yshop_store_guest_cash_ledger WHERE order_id=? AND shop_id=? AND currency='VND'
                """, BigDecimal.class, orderId, shopId);
        if (held.compareTo(order.total().subtract(before)) != 0 || due.compareTo(held) > 0) {
            throw exception(MISMATCH);
        }

        var now = LocalDateTime.now().withNano(0);
        // Khóa ca trước tồn kho, cùng thứ tự với hủy đơn, để hai thao tác không khóa chéo khi có người đang đóng ca.
        Long shiftId = openShift.lock(shopId);
        // Chưa pha thì món chưa dùng tới nguyên liệu. Đã pha thì chỉ bỏ các tem chưa in của ly đó.
        boolean restocked = order.status() == 0 && stock.restore(orderId, shopId, quantities);
        if (order.status() > 0) {
            source.lines().stream().filter(line -> quantities.containsKey(line.line().id())).forEach(line ->
                    labels.discard(orderId, actorId, line.line().name(), line.line().options(), line.line().note(),
                            quantities.get(line.line().id()), now));
        }
        record(orderId, shopId, actorId, shiftId, refunds.size() + 1, paymentSeq, method, items, due, text, restocked, key, hash, quantities, now);
        return saved(orderId, refunds(orderId), key, hash);
    }

    private static long pick(Source source, Map<Long, Integer> quantities) {
        var lines = source.lines().stream().collect(Collectors.toMap(line -> line.line().id(), Function.identity()));
        long items = 0;
        for (var choice : quantities.entrySet()) {
            var line = lines.get(choice.getKey());
            if (line == null) {
                throw exception(LINE_UNAVAILABLE);
            }
            if (choice.getValue() > line.left()) {
                throw exception(TOO_MANY, line.line().name(), line.left());
            }
            items += line.line().price() * choice.getValue();
        }
        return items;
    }

    private void record(Long orderId, Long shopId, Long actorId, Long shiftId, int seq, Integer paymentSeq, PayTypeEnum method, long items,
                        BigDecimal amount, String reason, boolean restocked, String key, String hash, Map<Long, Integer> quantities,
                        LocalDateTime now) {
        var gross = BigDecimal.valueOf(items);
        jdbc.update("""
                INSERT INTO yshop_store_order_refund
                    (order_id, seq, payment_seq, actor_id, method, items_amount, discount, amount, reason, restocked,
                     request_key, request_hash, refunded_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, orderId, seq, paymentSeq, actorId, method.getValue(), gross, gross.subtract(amount), amount, reason, restocked,
                key, hash, now);
        jdbc.batchUpdate("""
                INSERT INTO yshop_store_order_refund_item (refund_id, line_id, order_id, quantity)
                SELECT id, ?, order_id, ? FROM yshop_store_order_refund WHERE order_id=? AND seq=?
                """, quantities.entrySet().stream().map(line -> new Object[]{line.getKey(), line.getValue(), orderId, seq}).toList());
        jdbc.update("""
                INSERT INTO yshop_store_guest_cash_ledger
                    (order_id, shop_id, actor_id, event_type, method, event_key, currency, amount, occurred_at, shift_id)
                VALUES (?, ?, ?, 'REFUND', ?, ?, 'VND', ?, ?, ?)
                """, orderId, shopId, actorId, method.getValue(), GuestDeskCancellation.RETURN_KEY + seq, amount, now, shiftId);
        // Không đổi update_time: sơ đồ bàn dựa vào đó để tự nhả bàn quên dọn, nên hoàn đơn hôm trước không được chiếm lại bàn.
        if (jdbc.update("""
                UPDATE yshop_store_order SET refund_price=refund_price+?
                WHERE id=? AND shop_id=? AND paid=1 AND refund_status=0 AND status>=0
                """, amount, orderId, shopId) != 1) {
            throw exception(NOT_REFUNDABLE);
        }
    }

    /**
     * Cả đơn là một phần khi thu một lần. Đơn tách tiền thì mỗi lần thu là một phần. Riêng đơn có lần thu theo số tiền, như khách
     * chuyển thiếu qua VietQR, không biết ai trả ly nào nên cũng tính theo cả đơn.
     */
    private List<Source> sources(Long orderId, BigDecimal total, String payType, List<Refund> refunds) {
        var lines = payments.lines(orderId);
        var paid = payments.list(orderId);
        var prices = lines.stream().collect(Collectors.toMap(Line::id, Line::price));
        boolean byPayment = !paid.isEmpty() && paid.stream().allMatch(payment -> !payment.lines().isEmpty()
                && payment.lines().stream().mapToLong(line -> prices.get(line.lineId()) * line.quantity()).sum()
                == payment.items().longValueExact());
        if (!byPayment) {
            long gross = lines.stream().mapToLong(line -> line.price() * line.quantity()).sum();
            return List.of(source(null, payType, null, gross, total, lines, Line::quantity, refunds));
        }
        return paid.stream().map(payment -> {
            var cups = payment.lines().stream().collect(Collectors.toMap(PaidLine::lineId, PaidLine::quantity));
            return source(payment.seq(), payment.method(), payment, payment.items().longValueExact(), payment.amount(),
                    lines.stream().filter(line -> cups.containsKey(line.id())).toList(), line -> cups.get(line.id()), refunds);
        }).toList();
    }

    private static Source source(Integer seq, String method, Payment payment, long subtotal, BigDecimal amount, List<Line> lines,
                                 Function<Line, Integer> cups, List<Refund> refunds) {
        var mine = refunds.stream().filter(refund -> Objects.equals(refund.paymentSeq(), seq)).toList();
        var returned = new HashMap<Long, Integer>();
        mine.forEach(refund -> refund.lines().forEach(line -> returned.merge(line.lineId(), line.quantity(), Integer::sum)));
        // Lần hoàn ghi theo phần khác, nghĩa là cách chia đã đổi. Không đoán, để consistent() chặn lại.
        boolean mixed = seq == null && refunds.size() != mine.size();
        return new Source(seq, method, payment, subtotal, amount.longValueExact(),
                mine.stream().map(Refund::amount).mapToLong(BigDecimal::longValueExact).sum(), mixed,
                lines.stream().map(line -> new SourceLine(line, cups.apply(line), returned.getOrDefault(line.id(), 0))).toList());
    }

    private List<Refund> refunds(Long orderId) {
        var items = new HashMap<Long, List<PaidLine>>();
        jdbc.query("""
                SELECT r.refund_id, r.line_id, r.quantity, i.title
                FROM yshop_store_order_refund_item r JOIN yshop_store_order_cart_info i ON i.id=r.line_id
                WHERE r.order_id=? ORDER BY r.line_id
                """, rs -> {
            items.computeIfAbsent(rs.getLong("refund_id"), id -> new ArrayList<>())
                    .add(new PaidLine(rs.getLong("line_id"), rs.getString("title"), rs.getInt("quantity")));
        }, orderId);
        return jdbc.query("""
                SELECT r.id, r.seq, r.payment_seq, r.method, r.amount, r.reason, r.restocked, r.request_key, r.request_hash,
                       r.refunded_at, u.nickname
                FROM yshop_store_order_refund r LEFT JOIN system_users u ON u.id=r.actor_id
                WHERE r.order_id=? ORDER BY r.seq
                """, (rs, row) -> new Refund(rs.getInt("seq"), rs.getObject("payment_seq", Integer.class), rs.getString("method"),
                rs.getBigDecimal("amount"), rs.getString("reason"), rs.getBoolean("restocked"), rs.getString("request_key"),
                rs.getString("request_hash"), rs.getObject("refunded_at", LocalDateTime.class), rs.getString("nickname"),
                items.getOrDefault(rs.getLong("id"), List.of())), orderId);
    }

    /** Các lần đã hoàn để in trên phiếu. Nơi gọi đã kiểm tra chi nhánh. */
    List<RefundView> views(Long orderId) {
        return refunds(orderId).stream().map(Refund::view).toList();
    }

    /** Kết quả ngay sau lần hoàn đó, kể cả khi về sau đơn đã hoàn thêm hoặc đã hủy. */
    private static Refunded saved(Long orderId, List<Refund> refunds, String key, String hash) {
        var total = BigDecimal.ZERO;
        for (var refund : refunds) {
            total = total.add(refund.amount());
            if (key.equals(refund.requestKey())) {
                if (!hash.equals(refund.requestHash())) {
                    throw exception(REQUEST_CHANGED);
                }
                return new Refunded(orderId, money(total), refund.restocked(), refund.view());
            }
        }
        return null;
    }

    private static SourceView view(Source source) {
        return new SourceView(source.paymentSeq(), source.method(),
                source.payment() == null ? null : source.payment().paidAt(), Long.toString(source.subtotal()),
                Long.toString(source.discount()), Long.toString(source.amount()), Long.toString(source.refunded()),
                source.lines().stream().map(item -> new SourceLineView(item.line().id(), item.line().name(), item.line().options(),
                        item.line().note(), Long.toString(item.line().price()), item.quantity(), item.returned())).toList());
    }

    private static String money(BigDecimal value) {
        return value.toBigIntegerExact().toString();
    }

    private record Header(String orderId, Long numberId, BigDecimal total, BigDecimal refunded, String payType,
                          String preparationStatus, String paymentStatus, boolean refundable) {}

    private record SourceLine(Line line, int quantity, int returned) {
        int left() {
            return quantity - returned;
        }
    }

    private record Source(Integer paymentSeq, String method, Payment payment, long subtotal, long amount, long refunded,
                          boolean mixed, List<SourceLine> lines) {
        long discount() {
            return subtotal - amount;
        }

        long returnedItems() {
            return lines.stream().mapToLong(line -> line.line().price() * line.returned()).sum();
        }

        /** Số đã hoàn khớp với số ly đã hoàn. Lệch thì dừng lại thay vì tính tiếp trên số sai. */
        boolean consistent() {
            return !mixed && discount() >= 0 && SplitAllocation.due(discount(), subtotal, 0, returnedItems()) == refunded;
        }
    }

    private record Refund(int seq, Integer paymentSeq, String method, BigDecimal amount, String reason, boolean restocked,
                          String requestKey, String requestHash, LocalDateTime refundedAt, String cashier, List<PaidLine> lines) {
        RefundView view() {
            return new RefundView(seq, paymentSeq, method, money(amount), reason, cashier, refundedAt, lines);
        }
    }

    /** Số ly hoàn ở một dòng món. */
    public record Choice(Long lineId, Integer quantity) {}

    /** {@code refundable} là đơn đã thu đủ tại quầy, chưa hủy và sổ khớp. {@code sources} là các phần khách đã trả. */
    public record Detail(Long id, String orderId, Long numberId, String preparationStatus, String paymentStatus, String total,
                         String refunded, boolean refundable, List<SourceView> sources, List<RefundView> refunds) {}

    /** {@code paymentSeq} để trống khi hoàn theo cả đơn. */
    public record SourceView(Integer paymentSeq, String paymentMethod, LocalDateTime paidAt, String subtotal, String discount,
                             String amount, String refunded, List<SourceLineView> lines) {}

    public record SourceLineView(Long id, String name, List<String> options, String note, String unitPrice, int quantity,
                                 int returned) {}

    public record RefundView(int seq, Integer paymentSeq, String paymentMethod, String amount, String reason, String cashier,
                             LocalDateTime refundedAt, List<PaidLine> items) {}

    /** {@code refunded} là tổng đã hoàn của đơn sau lần này. */
    public record Refunded(Long id, String refunded, boolean restocked, RefundView refund) {}
}
