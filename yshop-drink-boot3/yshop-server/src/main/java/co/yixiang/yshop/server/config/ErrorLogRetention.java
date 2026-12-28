package co.yixiang.yshop.server.config;

import co.yixiang.yshop.module.infra.service.logger.ApiErrorLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.concurrent.TimeUnit;

/**
 * Xóa nhật ký lỗi cũ hơn 30 ngày, vì mỗi dòng có địa chỉ mạng và loại thiết bị của người dùng, kể cả khách đặt món.
 * Bản chạy thật tắt Quartz nên công việc dọn có sẵn không chạy. Số ngày này được ghi trong mẫu chính sách của quán.
 */
@Slf4j
@Configuration
@EnableScheduling
@Profile("prod")
@RequiredArgsConstructor
public class ErrorLogRetention {
    private static final int KEEP_DAYS = 30;
    private static final int BATCH = 500;

    private final ApiErrorLogService errorLogs;

    @Scheduled(initialDelay = 5, fixedDelay = 24 * 60, timeUnit = TimeUnit.MINUTES)
    public void clean() {
        int removed = errorLogs.cleanErrorLog(KEEP_DAYS, BATCH);
        if (removed > 0) {
            log.info("Đã xóa {} dòng nhật ký lỗi cũ hơn {} ngày.", removed, KEEP_DAYS);
        }
    }
}
