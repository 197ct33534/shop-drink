package co.yixiang.yshop.module.store.service.policy;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.store.service.storetable.StoreTableService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.stream.Stream;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/** Thông tin người bán và chính sách mà khách phải đồng ý trước khi gửi đơn. Bản đã công bố không sửa, chỉ thay bằng bản mới. */
@Service
@RequiredArgsConstructor
public class ShopPolicyService {
    // Mã riêng để trang khách tải lại chính sách và bỏ dấu đồng ý cũ.
    private static final ErrorCode NOT_AGREED = new ErrorCode(1009000111,
            "Chính sách của quán vừa cập nhật. Vui lòng tải lại trang, xem lại và đánh dấu đồng ý trước khi gửi đơn.");
    private static final ErrorCode UNAVAILABLE = new ErrorCode(404, "Không tìm thấy chính sách của quán.");
    private static final ErrorCode STALE = new ErrorCode(409, "Chính sách vừa được người khác công bố. Mở lại trước khi lưu.");
    private static final ErrorCode UNFINISHED = new ErrorCode(400, "Còn chỗ [điền ...] chưa điền. Vui lòng thay bằng thông tin của quán.");
    private static final String SELECT = """
            SELECT p.*, u.nickname FROM yshop_store_policy p LEFT JOIN system_users u ON u.id=p.published_by
            """;
    private static final RowMapper<Policy> POLICY = (rs, row) -> new Policy(rs.getLong("id"), rs.getInt("revision"),
            new Content(rs.getString("seller_name"), rs.getString("seller_address"), rs.getString("registration_no"),
                    rs.getString("phone"), rs.getString("email"), rs.getString("platform_notice"),
                    rs.getString("payment_terms"), rs.getString("refund_terms"), rs.getString("mutual_terms"),
                    rs.getString("complaint_terms"), rs.getString("privacy_terms")),
            rs.getObject("published_at", LocalDateTime.class), rs.getString("nickname"));

    private final JdbcTemplate jdbc;
    private final StoreTableService access;

    /** Mã bản đang áp dụng, trống khi chi nhánh chưa công bố. */
    public Long currentId(long shopId) {
        return jdbc.queryForList("SELECT id FROM yshop_store_policy WHERE shop_id=? ORDER BY revision DESC LIMIT 1",
                Long.class, shopId).stream().findFirst().orElse(null);
    }

    /**
     * Khách phải đồng ý với đúng bản đang áp dụng. Gọi sau khi đã tìm đơn cũ của yêu cầu gửi lặp.
     * Trả về mã bản để ghi vào đơn, trống khi chi nhánh chưa công bố.
     */
    public Long requireAgreed(long shopId, Long agreedId) {
        Long current = currentId(shopId);
        if (current != null && !current.equals(agreedId)) {
            throw exception(NOT_AGREED);
        }
        return current;
    }

    /** Cho khách. Bản cũ vẫn đọc được, để xem lại điều kiện lúc đặt đơn. Không trả tên người công bố. */
    public Policy published(long id) {
        var policy = jdbc.query(SELECT + " WHERE p.id=?", POLICY, id).stream().findFirst()
                .orElseThrow(() -> exception(UNAVAILABLE));
        return new Policy(policy.id(), policy.revision(), policy.content(), policy.publishedAt(), null);
    }

    @Transactional(readOnly = true)
    public Config config(Long shopId) {
        access.requireShopAccess(shopId);
        var shop = jdbc.queryForMap("SELECT name, address, mobile FROM yshop_store_shop WHERE id=?", shopId);
        return new Config(shopId, current(shopId), (String) shop.get("name"), (String) shop.get("address"),
                (String) shop.get("mobile"));
    }

    /** {@code seenRevision} là bản người sửa đang thấy, 0 khi chưa có, để hai quản lý không ghi đè nhau. */
    @Transactional
    public Policy publish(Long shopId, int seenRevision, Content content) {
        access.requireShopAccess(shopId);
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        var clean = content.clean();
        if (clean.values().anyMatch(value -> value != null && value.toLowerCase().contains("[điền"))) {
            throw exception(UNFINISHED);
        }
        var current = current(shopId);
        if ((current == null ? 0 : current.revision()) != seenRevision) {
            throw exception(STALE);
        }
        if (current != null && current.content().equals(clean)) {
            return current; // không đổi gì thì khách không phải đồng ý lại
        }
        try {
            jdbc.update("""
                    INSERT INTO yshop_store_policy (shop_id, revision, seller_name, seller_address, registration_no, phone, email,
                        platform_notice, payment_terms, refund_terms, mutual_terms, complaint_terms, privacy_terms,
                        published_by, published_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, shopId, seenRevision + 1, clean.sellerName(), clean.sellerAddress(), clean.registrationNo(),
                    clean.phone(), clean.email(), clean.platformNotice(), clean.paymentTerms(), clean.refundTerms(),
                    clean.mutualTerms(), clean.complaintTerms(), clean.privacyTerms(), actorId, LocalDateTime.now().withNano(0));
        } catch (DuplicateKeyException duplicate) {
            throw exception(STALE);
        }
        return current(shopId);
    }

    private Policy current(Long shopId) {
        return jdbc.query(SELECT + " WHERE p.shop_id=? ORDER BY p.revision DESC LIMIT 1", POLICY, shopId)
                .stream().findFirst().orElse(null);
    }

    /** {@code registrationNo} là mã số thuế hoặc số đăng ký kinh doanh. {@code platformNotice} là mã hoặc ngày thông báo với cơ quan quản lý. */
    public record Content(String sellerName, String sellerAddress, String registrationNo, String phone, String email,
                          String platformNotice, String paymentTerms, String refundTerms, String mutualTerms,
                          String complaintTerms, String privacyTerms) {
        private Content clean() {
            return new Content(text(sellerName), text(sellerAddress), text(registrationNo), text(phone), text(email),
                    text(platformNotice), text(paymentTerms), text(refundTerms), text(mutualTerms), text(complaintTerms),
                    text(privacyTerms));
        }

        private Stream<String> values() {
            return Stream.of(sellerName, sellerAddress, registrationNo, phone, email, platformNotice, paymentTerms,
                    refundTerms, mutualTerms, complaintTerms, privacyTerms);
        }

        private static String text(String value) {
            return value == null || value.isBlank() ? null : value.strip().replace("\r\n", "\n");
        }
    }

    public record Policy(Long id, int revision, Content content, LocalDateTime publishedAt, String publishedBy) {}

    /** {@code current} trống khi chưa công bố. Tên, địa chỉ và số điện thoại lấy từ chi nhánh để điền sẵn. */
    public record Config(Long shopId, Policy current, String shopName, String shopAddress, String shopPhone) {}
}
