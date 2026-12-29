package co.yixiang.yshop.module.order.service.storeorder;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class GuestDeskPreparation {
    private static final ErrorCode ORDER_UNAVAILABLE = new ErrorCode(404, "Không tìm thấy đơn.");
    private static final ErrorCode INVALID_TRANSITION = new ErrorCode(409, "Không thể chuyển đơn sang trạng thái này.");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final GuestDeskLabelQueue labelQueue;

    // READ_COMMITTED: tạo tem phải thấy ly vừa được hoàn trong lúc chờ khóa đơn.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result advance(Long id, Long requestedShop, State next) {
        return advance(id, requestedShop, next, false);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Result advanceDelivery(Long id, Long requestedShop, State next) {
        return advance(id, requestedShop, next, true);
    }

    private Result advance(Long id, Long requestedShop, State next, boolean delivery) {
        Long shopId = guestOrders.requireShop(requestedShop);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        String scope = delivery ? GuestOrderScope.DELIVERY : GuestOrderScope.DESK;
        var states = jdbc.queryForList("""
                SELECT status FROM yshop_store_order
                WHERE id=? AND shop_id=? AND uid=0
                  AND %s
                  AND COALESCE(is_system_del,0)=0
                FOR UPDATE
                """.formatted(scope), Integer.class, id, shopId);
        if (states.isEmpty()) {
            throw exception(delivery ? new ErrorCode(404, "Không tìm thấy đơn giao hàng.") : ORDER_UNAVAILABLE);
        }

        int previous = states.get(0);
        if (previous == next.code) {
            return new Result(id, next);
        }
        if (previous < State.PENDING.code || next.code != previous + 1) {
            throw exception(INVALID_TRANSITION);
        }

        var now = LocalDateTime.now();
        if (jdbc.update("""
                UPDATE yshop_store_order SET status=?, update_time=?
                WHERE id=? AND shop_id=? AND status=?
                """, next.code, now, id, shopId, previous) != 1) {
            throw exception(INVALID_TRANSITION);
        }
        jdbc.update("""
                INSERT INTO yshop_store_guest_prep_log (order_id, actor_id, previous_status, next_status, changed_at)
                VALUES (?, ?, ?, ?, ?)
                """, id, actorId, previous, next.code, now);
        if (!delivery && previous == State.PENDING.code && next == State.PREPARING) {
            labelQueue.enqueue(id, shopId, now);
        }
        return new Result(id, next);
    }

    public enum State {
        PENDING(0), PREPARING(1), READY(2), COMPLETED(3);

        private final int code;

        State(int code) {
            this.code = code;
        }
    }

    public record Result(Long id, State preparationStatus) {}
}
