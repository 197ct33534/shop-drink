package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService.QuoteLine;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;
import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class GuestDeskLabelQueue {
    private static final ErrorCode INVALID_SNAPSHOT = new ErrorCode(409, "Đơn thiếu thông tin món để tạo tem.");
    private static final ErrorCode STALE_STATE = new ErrorCode(409, "Trạng thái tem đã thay đổi. Vui lòng tải lại.");
    private static final ErrorCode REASON_REQUIRED = new ErrorCode(400, "Vui lòng nhập lý do.");
    private static final String QUEUE_ROWS = """
            FROM yshop_store_guest_label_job j
            JOIN yshop_store_order o ON o.id=j.order_id AND o.status IN (1, 2, 3)
            WHERE j.status<>'VOID' AND j.shop_id=? AND COALESCE(o.is_system_del,0)=0 AND (? IS NULL OR j.order_id=?)
            """;

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;

    @Value("${YSHOP_GUEST_PRINT_QUEUE_ENABLED:false}")
    private boolean enabled;

    // Called from the preparation transaction, while the parent order row is locked.
    public void enqueue(Long orderId, Long shopId, LocalDateTime now) {
        if (!enabled) {
            return;
        }
        var headers = jdbc.query("""
                SELECT number_id, %s AS table_label, service_mode, total_num
                FROM yshop_store_order WHERE id=? AND shop_id=?
                """.formatted(GuestOrderScope.SERVING_LABEL), (row, index) -> new LabelHeader(row.getLong("number_id"),
                GuestOrderScope.placeLabel(row.getString("table_label"), row.getString("service_mode")),
                row.getInt("total_num")), orderId, shopId);
        if (headers.size() != 1) {
            throw exception(INVALID_SNAPSHOT);
        }
        var header = headers.get(0);
        var lines = jdbc.query("""
                SELECT i.title, i.number, i.cart_info, %s AS returned
                FROM yshop_store_order_cart_info i WHERE i.oid=? ORDER BY i.id
                """.formatted(GuestOrderScope.RETURNED_CUPS), (row, index) -> {
            var item = JsonUtils.parseObject(row.getString("cart_info"), QuoteLine.class);
            if (item == null || item.sku() == null || row.getInt("number") <= 0) {
                throw exception(INVALID_SNAPSHOT);
            }
            String options = JsonUtils.toJsonString(item.optionLabels());
            return new LabelLine(row.getString("title"), row.getInt("number"), row.getInt("returned"), options, item.note());
        }, orderId);
        int ordered = lines.stream().mapToInt(LabelLine::quantity).sum();
        // Ly đã hoàn trước khi pha thì không làm và không có tem.
        int total = lines.stream().mapToInt(LabelLine::cups).sum();
        if (total <= 0 || ordered != header.totalCups()) {
            throw exception(INVALID_SNAPSHOT);
        }
        List<Object[]> jobs = new ArrayList<>(total);
        for (var line : lines) {
            for (int cup = 0; cup < line.cups(); cup++) {
                jobs.add(new Object[]{orderId, shopId, header.number(), header.table(), line.title(),
                        line.options(), line.note(), jobs.size() + 1, total, now});
            }
        }
        jdbc.batchUpdate("""
                INSERT INTO yshop_store_guest_label_job
                    (order_id, shop_id, order_number, table_label, title, options, note, cup_number, total_cups, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, jobs);
    }

    /**
     * Bỏ tem của các ly vừa hoàn, chỉ khi tem chưa in hoặc in lỗi. Bỏ ly có số lớn trước. Tem đã in hoặc đang mở in thì giữ nguyên.
     * Nơi gọi đã khóa đơn.
     */
    void discard(Long orderId, Long actorId, String title, List<String> options, String note, int cups, LocalDateTime now) {
        jdbc.query("""
                SELECT id, title, options, note, status, attempt FROM yshop_store_guest_label_job
                WHERE order_id=? AND status IN ('PENDING','FAILED') ORDER BY cup_number DESC FOR UPDATE
                """, (row, index) -> title.equals(row.getString("title")) && Objects.equals(note, row.getString("note"))
                && options.equals(JsonUtils.parseArray(row.getString("options"), String.class))
                ? new LabelState(row.getLong("id"), row.getString("status"), row.getInt("attempt")) : null, orderId)
                .stream().filter(Objects::nonNull).limit(cups).forEach(job -> {
            jdbc.update("UPDATE yshop_store_guest_label_job SET status='VOID' WHERE id=?", job.id());
            jdbc.update("""
                    INSERT INTO yshop_store_guest_label_event
                        (job_id, actor_id, attempt, action, previous_status, next_status, reason, changed_at)
                    VALUES (?, ?, ?, 'VOID', ?, 'VOID', 'Đã hoàn tiền ly này', ?)
                    """, job.id(), actorId, job.attempt(), job.status(), now);
        });
    }

    public PageResult<LabelJob> pending(Long requestedShop, Long orderId, PageParam page) {
        Long shopId = guestOrders.requireShop(requestedShop);
        if (!enabled) {
            return PageResult.empty(0L);
        }
        Long total = jdbc.queryForObject("SELECT COUNT(*) " + QUEUE_ROWS, Long.class, shopId, orderId, orderId);
        var jobs = jdbc.query("""
                SELECT j.id, j.order_id, j.order_number, j.table_label, j.title, j.options, j.note,
                       j.cup_number, j.total_cups, j.status, j.attempt,
                       (SELECT COUNT(*) FROM yshop_store_guest_label_job kept WHERE kept.order_id=j.order_id AND kept.status<>'VOID') AS label_count
                """ + QUEUE_ROWS + " ORDER BY (j.status='PRINTED'), j.id LIMIT ? OFFSET ?", (row, index) -> new LabelJob(
                row.getLong("id"), row.getLong("order_id"), row.getLong("order_number"),
                row.getString("table_label"), row.getString("title"),
                JsonUtils.parseArray(row.getString("options"), String.class), row.getString("note"),
                row.getInt("cup_number"), row.getInt("total_cups"), row.getString("status"), row.getInt("attempt"),
                row.getInt("label_count")),
                shopId, orderId, orderId, page.getPageSize(), (page.getPageNo() - 1L) * page.getPageSize());
        return new PageResult<>(jobs, total);
    }

    @Transactional
    public LabelState change(Long id, Long requestedShop, int attempt, Action action, String reason) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (!enabled || actorId == null) {
            throw exception(FORBIDDEN);
        }
        var orderIds = jdbc.queryForList("""
                SELECT order_id FROM yshop_store_guest_label_job WHERE id=? AND shop_id=?
                """, Long.class, id, shopId);
        if (orderIds.isEmpty()) {
            throw exception(NOT_FOUND);
        }
        // Lock order before job, matching the order used when jobs are enqueued.
        var orders = jdbc.queryForList("""
                SELECT id FROM yshop_store_order WHERE id=? AND shop_id=? AND status IN (1,2,3)
                  AND COALESCE(is_system_del,0)=0 FOR UPDATE
                """, Long.class, orderIds.get(0), shopId);
        if (orders.isEmpty()) {
            throw exception(NOT_FOUND);
        }
        var rows = jdbc.query("""
                SELECT status, attempt FROM yshop_store_guest_label_job
                WHERE id=? AND shop_id=? FOR UPDATE
                """, (row, index) -> new LabelState(id, row.getString("status"), row.getInt("attempt")), id, shopId);
        if (rows.isEmpty()) {
            throw exception(NOT_FOUND);
        }
        var previous = rows.get(0);
        if (previous.attempt() != attempt || !action.permits(previous.status())) {
            throw exception(STALE_STATE);
        }
        String note = reason == null ? null : reason.strip();
        if ((action == Action.FAIL || action == Action.RETRY) && (note == null || note.isEmpty())) {
            throw exception(REASON_REQUIRED);
        }
        int nextAttempt = action == Action.CLAIM || action == Action.RETRY ? Math.incrementExact(attempt) : attempt;
        jdbc.update("""
                UPDATE yshop_store_guest_label_job SET status=?, attempt=? WHERE id=?
                """, action.nextStatus, nextAttempt, id);
        jdbc.update("""
                INSERT INTO yshop_store_guest_label_event
                    (job_id, actor_id, attempt, action, previous_status, next_status, reason, changed_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, id, actorId, nextAttempt, action.name(), previous.status(), action.nextStatus, note, LocalDateTime.now());
        return new LabelState(id, action.nextStatus, nextAttempt);
    }

    public enum Action {
        CLAIM("UNKNOWN", "PENDING"),
        CONFIRM("PRINTED", "UNKNOWN"),
        FAIL("FAILED", "UNKNOWN"),
        RETRY("UNKNOWN", "FAILED", "UNKNOWN");

        private final String nextStatus;
        private final List<String> allowedStatuses;

        Action(String nextStatus, String... allowedStatuses) {
            this.nextStatus = nextStatus;
            this.allowedStatuses = List.of(allowedStatuses);
        }

        boolean permits(String status) {
            return allowedStatuses.contains(status);
        }
    }

    private record LabelHeader(long number, String table, int totalCups) {}

    private record LabelLine(String title, int quantity, int returned, String options, String note) {
        int cups() {
            return quantity - returned;
        }
    }

    /** {@code totalCups} là số in trên tem. {@code labelCount} là số tem đơn còn lại, ít hơn khi có ly đã hoàn. */
    public record LabelJob(Long id, Long orderId, Long orderNumber, String tableLabel, String title,
                           List<String> options, String note, int cupNumber, int totalCups, String status, int attempt,
                           int labelCount) {}

    public record LabelState(Long id, String status, int attempt) {}
}
