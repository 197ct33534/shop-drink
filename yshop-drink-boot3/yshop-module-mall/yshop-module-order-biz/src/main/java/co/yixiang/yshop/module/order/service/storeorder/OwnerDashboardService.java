package co.yixiang.yshop.module.order.service.storeorder;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.stream.IntStream;

import static co.yixiang.yshop.framework.common.util.date.DateUtils.TIME_ZONE_DEFAULT;

@Service
@RequiredArgsConstructor
public class OwnerDashboardService {
    private static final int REVENUE_DAYS = 7;
    private static final String PAID_ORDERS = """
            o.shop_id=? AND o.uid=0 AND o.currency='VND'
            AND COALESCE(o.is_system_del,0)=0 AND o.paid=1 AND o.status>=0 AND o.refund_status=0
            AND o.pay_time>=? AND o.pay_time<?
            AND (%s OR %s)
            """.formatted(GuestOrderScope.DESK, GuestOrderScope.DELIVERY);
    private static final Sales NO_SALES = new Sales(0, 0, "0");

    private final JdbcTemplate jdbc;
    private final GuestDeskOrderQuery guestOrders;
    private final GuestDeskCash cash;

    @Transactional(readOnly = true)
    public Dashboard summary(Long requestedShop) {
        Long shopId = guestOrders.requireShop(requestedShop);
        LocalDate today = LocalDate.now(ZoneId.of(TIME_ZONE_DEFAULT));
        LocalDate yesterday = today.minusDays(1);
        LocalDate firstDay = today.minusDays(REVENUE_DAYS - 1L);
        LocalDateTime end = today.plusDays(1).atStartOfDay();

        // Each point uses the same 24-hour reconciliation as the cashier's shift report.
        var revenue = IntStream.range(0, REVENUE_DAYS)
                .mapToObj(firstDay::plusDays)
                .map(day -> revenue(shopId, day))
                .toList();
        var dailySales = jdbc.query("""
                SELECT DATE(o.pay_time) AS sale_day, COUNT(*) AS orders,
                       COALESCE(SUM(o.total_num-(SELECT COALESCE(SUM(r.quantity),0) FROM yshop_store_order_refund_item r
                                                 WHERE r.order_id=o.id)),0) AS cups,
                       ROUND(AVG(o.pay_price-o.refund_price)) AS average_value
                FROM yshop_store_order o
                WHERE %s
                GROUP BY DATE(o.pay_time)
                """.formatted(PAID_ORDERS), rs -> {
            var sales = new HashMap<LocalDate, Sales>();
            while (rs.next()) {
                sales.put(rs.getObject("sale_day", LocalDate.class), new Sales(rs.getLong("orders"),
                        rs.getLong("cups"), rs.getBigDecimal("average_value").toBigIntegerExact().toString()));
            }
            return sales;
        }, shopId, yesterday.atStartOfDay(), end);

        return new Dashboard(dailySales.getOrDefault(today, NO_SALES), dailySales.getOrDefault(yesterday, NO_SALES),
                revenue, topDrinks(shopId, today.atStartOfDay(), end), topDrinks(shopId, firstDay.atStartOfDay(), end),
                queue(shopId));
    }

    private RevenueDay revenue(Long shopId, LocalDate day) {
        LocalDateTime from = day.atStartOfDay();
        LocalDateTime to = day.plusDays(1).atStartOfDay();
        var shift = cash.reconcile(shopId, from, to);
        // Ca thu ngân ghi mọi khoản VietQR đã nhận. Doanh thu chỉ tính đơn còn hiệu lực như ô "hôm nay":
        // đơn đã hủy đang chờ hoàn hoặc đã hoàn tiền không còn là doanh thu, và VietQR không có dòng hoàn trong sổ quầy.
        // Đơn trả tại quầy đã hủy nhưng chưa trả lại tiền vẫn nằm trong sổ, và được trừ vào ngày trả tiền.
        var settled = shift.vietQr() == null ? BigDecimal.ZERO : jdbc.queryForObject("""
                SELECT COALESCE(SUM(e.amount),0)
                FROM yshop_store_guest_vietqr_event e
                JOIN yshop_store_order o ON o.id=e.order_id
                WHERE e.shop_id=? AND e.currency='VND' AND e.outcome='SETTLED' AND e.provider='SIMULATED'
                  AND e.received_at>=? AND e.received_at<?
                  AND o.status>=0 AND o.refund_status=0
                """, BigDecimal.class, shopId, from, to);
        return new RevenueDay(day.toString(), new BigInteger(shift.net())
                .add(new BigInteger(shift.transfer().net())).add(settled.toBigIntegerExact()).toString());
    }

    private List<TopDrink> topDrinks(Long shopId, LocalDateTime from, LocalDateTime to) {
        return jdbc.query("""
                SELECT MAX(NULLIF(TRIM(i.title), '')) AS title, SUM(i.number-%s) AS cups
                FROM yshop_store_order o
                JOIN yshop_store_order_cart_info i ON i.oid=o.id
                WHERE %s AND i.number>0
                GROUP BY i.product_id
                HAVING cups>0
                ORDER BY cups DESC, i.product_id
                LIMIT 5
                """.formatted(GuestOrderScope.RETURNED_CUPS, PAID_ORDERS), (rs, row) -> new TopDrink(rs.getString("title"), rs.getLong("cups")),
                shopId, from, to);
    }

    private PrepQueue queue(Long shopId) {
        return jdbc.queryForObject("""
                SELECT COUNT(CASE WHEN status=0 THEN 1 END) AS pending,
                       COUNT(CASE WHEN status=1 THEN 1 END) AS preparing
                FROM yshop_store_order
                WHERE shop_id=? AND uid=0 AND %s
                  AND COALESCE(is_system_del,0)=0 AND status IN (0,1)
                """.formatted(GuestOrderScope.DESK), (rs, row) -> new PrepQueue(rs.getLong("pending"), rs.getLong("preparing")), shopId);
    }

    public record Dashboard(Sales today, Sales yesterday, List<RevenueDay> revenue, List<TopDrink> topToday,
                            List<TopDrink> topWeek, PrepQueue queue) {}

    public record Sales(long orders, long cups, String averageValue) {}

    public record RevenueDay(String date, String net) {}

    public record TopDrink(String title, long cups) {}

    public record PrepQueue(long pending, long preparing) {}
}
