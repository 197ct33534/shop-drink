package co.yixiang.yshop.module.order.service.storeorder;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Ca đang mở của chi nhánh, dùng khi ghi một khoản vào sổ quầy. */
@Component
@RequiredArgsConstructor
class OpenShift {
    private final JdbcTemplate jdbc;

    /**
     * Mã ca đang mở, hoặc null khi quán không mở ca. Giữ khóa đọc tới hết giao dịch: đóng ca phải chờ khoản này ghi xong,
     * còn khoản tới sau lúc đóng ca không còn thấy ca cũ. Nhờ vậy số chốt ca không bỏ sót và không đổi về sau.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Long lock(Long shopId) {
        return jdbc.queryForList("SELECT id FROM yshop_store_cash_shift WHERE shop_id=? AND open_marker=1 FOR SHARE",
                Long.class, shopId).stream().findFirst().orElse(null);
    }
}
