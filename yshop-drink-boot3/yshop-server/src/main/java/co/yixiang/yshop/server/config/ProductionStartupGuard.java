package co.yixiang.yshop.server.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/** Stops a shop's server from starting with demo payments, mock login or passwords published in this repository. */
@Component
@Profile("prod")
public class ProductionStartupGuard implements InitializingBean {

    private static final int MIN_PASSWORD_LENGTH = 12;
    /** AuthLoginReqVO refuses a longer password, so a longer one would lock the owner out for good. */
    private static final int MAX_PASSWORD_LENGTH = 16;

    /** Password hashes committed in sql/yixiang-drink-open.sql and sql/vn-local-fixture.sql. */
    static final List<String> PUBLISHED_HASHES = List.of(
            "$2a$10$mRMIYLDtRHlf6.9ipiqH1.Z.bh/R9dO9d5iHiGYPigi6r5KOoR2Wm",
            "$2a$10$11U48RhyJ5pSBYWSn12AD./ld671.ycSzJHbyrtpeoMeYiw31eo8a",
            "$2a$04$JTIqo.OqDIy/QnGD8DyalOuD2S10Rdz20abG1Vw7uaU5xDjBqEWky",
            "$2a$10$BZEoY1bs6O4h053n.vDRbuxro92WtIlsh05NJdVx0k/CUe.5HQG62");

    private final JdbcTemplate jdbc;
    private final String vietQrMode;
    private final String deliveryMode;
    private final boolean mockLogin;
    private final String initialAdminPassword;

    public ProductionStartupGuard(JdbcTemplate jdbc,
                                  @Value("${YSHOP_GUEST_VIETQR_MODE:off}") String vietQrMode,
                                  @Value("${YSHOP_DELIVERY_MAP_MODE:off}") String deliveryMode,
                                  @Value("${yshop.security.mock-enable:false}") boolean mockLogin,
                                  @Value("${YSHOP_INITIAL_ADMIN_PASSWORD:}") String initialAdminPassword) {
        this.jdbc = jdbc;
        this.vietQrMode = vietQrMode;
        this.deliveryMode = deliveryMode;
        this.mockLogin = mockLogin;
        this.initialAdminPassword = initialAdminPassword;
    }

    @Override
    public void afterPropertiesSet() {
        if ("simulated".equals(vietQrMode) || "simulated".equals(deliveryMode)) {
            throw new IllegalStateException("Bản chạy thật không dùng VietQR hoặc giao hàng mô phỏng. "
                    + "Đặt YSHOP_GUEST_VIETQR_MODE=off và YSHOP_DELIVERY_MAP_MODE=off.");
        }
        if (mockLogin) {
            throw new IllegalStateException("Bản chạy thật không dùng đăng nhập giả lập. "
                    + "Đặt YSHOP_MOCK_AUTH_ENABLED=false.");
        }
        if (!initialAdminPassword.isEmpty()) {
            replacePublishedAdminPassword();
        }
        String marks = String.join(",", PUBLISHED_HASHES.stream().map(hash -> "?").toList());
        List<String> users = jdbc.queryForList("SELECT username FROM system_users WHERE deleted=0 AND status=0 "
                + "AND password IN (" + marks + ") ORDER BY id", String.class, PUBLISHED_HASHES.toArray());
        if (!users.isEmpty()) {
            throw new IllegalStateException("Tài khoản còn mật khẩu mặc định đã công khai: " + String.join(", ", users)
                    + ". Đặt YSHOP_INITIAL_ADMIN_PASSWORD cho tài khoản admin và khóa các tài khoản còn lại.");
        }
    }

    private void replacePublishedAdminPassword() {
        if (initialAdminPassword.length() < MIN_PASSWORD_LENGTH || initialAdminPassword.length() > MAX_PASSWORD_LENGTH) {
            throw new IllegalStateException("YSHOP_INITIAL_ADMIN_PASSWORD cần từ "
                    + MIN_PASSWORD_LENGTH + " đến " + MAX_PASSWORD_LENGTH + " ký tự.");
        }
        // Only replaces the published password, so leaving the variable set never undoes a later change.
        jdbc.update("UPDATE system_users SET password=? WHERE username='admin' AND deleted=0 AND password=?",
                new BCryptPasswordEncoder().encode(initialAdminPassword), PUBLISHED_HASHES.get(0));
    }
}
