package co.yixiang.yshop.module.store.service.hours;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.store.service.hours.ShopHours.Pause;
import co.yixiang.yshop.module.store.service.hours.ShopHours.SpecialDay;
import co.yixiang.yshop.module.store.service.hours.ShopHours.State;
import co.yixiang.yshop.module.store.service.hours.ShopHours.Status;
import co.yixiang.yshop.module.store.service.hours.ShopHours.Window;
import co.yixiang.yshop.module.store.service.storetable.StoreTableService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

/** Lịch bán và tạm ngừng nhận đơn của khách. Bán tại quầy không đi qua lớp này. */
@Service
@RequiredArgsConstructor
public class ShopHoursService {
    // Mã riêng để trang khách giữ giỏ, khóa nút gửi và nói đúng lý do.
    private static final ErrorCode NOT_ACCEPTING = new ErrorCode(1009000110, "{}");
    private static final ErrorCode STALE = new ErrorCode(409, "Lịch bán vừa được người khác sửa. Tải lại trước khi lưu.");
    private static final ErrorCode EMPTY_WEEK = new ErrorCode(400,
            "Lịch tuần cần ít nhất một khung giờ. Muốn ngừng nhận đơn, dùng Tạm ngừng nhận đơn QR.");
    private static final ErrorCode OVERLAP = new ErrorCode(400, "Khung giờ {} bị chồng lên nhau.");
    private static final ErrorCode DUPLICATE_DAY = new ErrorCode(400, "Ngày {} được khai báo hai lần.");
    private static final ErrorCode INVALID_DAY = new ErrorCode(400, "Ngày {} không hợp lệ.");
    private static final ErrorCode DAY_RANGE = new ErrorCode(400, "Ngày {} đã qua hoặc cách hôm nay hơn một năm.");
    private static final ErrorCode REASON_REQUIRED = new ErrorCode(400, "Vui lòng nhập lý do.");
    private static final ErrorCode RESUME_RANGE = new ErrorCode(400, "Giờ nhận đơn lại phải sau lúc này và trong vòng 7 ngày.");

    private final JdbcTemplate jdbc;
    private final StoreTableService access;

    @Transactional(readOnly = true)
    public Status status(long shopId, Instant now) {
        return load(shopId, today(now)).at(now);
    }

    /** Từ chối đơn mới của khách khi quán ngoài giờ, nghỉ hoặc tạm ngừng. Gọi sau khi đã tìm đơn cũ của yêu cầu gửi lặp. */
    @Transactional(readOnly = true)
    public void requireAccepting(long shopId) {
        var status = status(shopId, Instant.now());
        // Chi nhánh đã tắt hẳn không có giờ mở lại, để nơi gọi báo lỗi như trước.
        if (status.state() != State.OPEN && !jdbc.queryForList(
                "SELECT id FROM yshop_store_shop WHERE id=? AND status=1 AND deleted=b'0'", Long.class, shopId).isEmpty()) {
            throw exception(NOT_ACCEPTING, status.message());
        }
    }

    // ---- Lịch bán, cho quản lý

    @Transactional(readOnly = true)
    public Config config(Long shopId) {
        access.requireShopAccess(shopId);
        return config(shopId, Instant.now());
    }

    /** Ghi lại toàn bộ lịch. {@code version} là bản người sửa đang thấy, để hai quản lý không ghi đè nhau. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Config save(Long shopId, int version, Draft draft) {
        access.requireShopAccess(shopId);
        var now = Instant.now();
        var hours = parse(draft, today(now));
        if (lock(shopId) != version) {
            throw exception(STALE);
        }
        jdbc.update("UPDATE yshop_store_hours SET weekly_enabled=?, version=version+1, updated_by=?, updated_at=? WHERE shop_id=?",
                draft.weeklyEnabled(), actor(), local(now), shopId);
        // Lịch của hôm qua vẫn cần cho khung giờ tràn qua nửa đêm. Các ngày cũ hơn không còn tác dụng.
        jdbc.update("DELETE FROM yshop_store_hours_window WHERE shop_id=?", shopId);
        jdbc.update("DELETE FROM yshop_store_hours_special WHERE shop_id=?", shopId);
        var rows = new ArrayList<Object[]>();
        hours.weekly().forEach((weekday, windows) -> windows.forEach(window ->
                rows.add(new Object[]{shopId, weekday.getValue(), null, window.opensAt(), window.closesAt()})));
        hours.specialDays().forEach((day, special) -> {
            jdbc.update("INSERT INTO yshop_store_hours_special (shop_id, day, note) VALUES (?, ?, ?)", shopId, day, special.note());
            special.windows().forEach(window ->
                    rows.add(new Object[]{shopId, null, day, window.opensAt(), window.closesAt()}));
        });
        jdbc.batchUpdate("INSERT INTO yshop_store_hours_window (shop_id, weekday, day, opens_at, closes_at) VALUES (?, ?, ?, ?, ?)", rows);
        return config(shopId, now);
    }

    /** Khách sẽ thấy gì vào một thời điểm nếu lưu lịch này. Không tính lần tạm ngừng đang có. */
    public Status preview(Long shopId, Draft draft, Instant at) {
        access.requireShopAccess(shopId);
        var hours = parse(draft, today(Instant.now()));
        return new ShopHours(draft.weeklyEnabled() ? hours.weekly() : null, hours.specialDays(), null).at(at);
    }

    // ---- Tạm ngừng, cho người ở quầy

    @Transactional(readOnly = true)
    public Desk desk(Long shopId) {
        access.requireShopAccess(shopId);
        return desk(shopId, Instant.now());
    }

    /** Tạm ngừng, hoặc đổi lý do và giờ mở lại khi đang tạm ngừng. {@code resumeAt} trống nghĩa là chờ nhân viên mở lại. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Desk pause(Long shopId, String reason, Instant resumeAt) {
        access.requireShopAccess(shopId);
        Long actorId = actor();
        String text = text(reason);
        if (text == null) {
            throw exception(REASON_REQUIRED);
        }
        lock(shopId);
        var now = Instant.now();
        if (resumeAt != null && (!resumeAt.isAfter(now) || resumeAt.isAfter(now.plus(7, ChronoUnit.DAYS)))) {
            throw exception(RESUME_RANGE);
        }
        // Làm tròn lên phút, để giờ hiện ra cho khách không sớm hơn giờ mở thật.
        var until = resumeAt == null ? null : local(resumeAt.plusMillis(59_999)).truncatedTo(ChronoUnit.MINUTES);
        var active = activePause(shopId);
        boolean repeated = active != null && active.inEffect(local(now)) && actorId.equals(active.actorId())
                && text.equals(active.reason()) && Objects.equals(until, active.resumeAt());
        if (!repeated) {
            finish(active, now, actorId);
            jdbc.update("INSERT INTO yshop_store_order_pause (shop_id, reason, resume_at, paused_by, paused_at) VALUES (?, ?, ?, ?, ?)",
                    shopId, text, until, actorId, local(now));
        }
        return desk(shopId, now);
    }

    /** Nhận đơn lại. Gọi khi không tạm ngừng thì không đổi gì. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Desk resume(Long shopId) {
        access.requireShopAccess(shopId);
        lock(shopId);
        var now = Instant.now();
        finish(activePause(shopId), now, actor());
        return desk(shopId, now);
    }

    /** Lần tạm ngừng đã hết giờ thì ghi là tự mở lại đúng giờ hẹn, không gán cho người vừa thao tác. */
    private void finish(ActivePause active, Instant now, Long actorId) {
        if (active == null) {
            return;
        }
        boolean inEffect = active.inEffect(local(now));
        jdbc.update("UPDATE yshop_store_order_pause SET active_marker=NULL, resumed_by=?, resumed_at=? WHERE id=?",
                inEffect ? actorId : null, inEffect ? local(now) : active.resumeAt(), active.id());
    }

    // ---- Đọc dữ liệu

    private ShopHours load(long shopId, LocalDate today) {
        boolean weeklyEnabled = !jdbc.queryForList("SELECT shop_id FROM yshop_store_hours WHERE shop_id=? AND weekly_enabled=1",
                Long.class, shopId).isEmpty();
        var stored = stored(shopId, today);
        var pause = activePause(shopId);
        return new ShopHours(weeklyEnabled ? stored.weekly() : null, stored.specialDays(),
                pause == null ? null : new Pause(pause.reason(), pause.resumeAt()));
    }

    private ShopHours stored(long shopId, LocalDate today) {
        var weekly = new EnumMap<DayOfWeek, List<Window>>(DayOfWeek.class);
        var special = new TreeMap<LocalDate, SpecialDay>();
        jdbc.query("SELECT day, note FROM yshop_store_hours_special WHERE shop_id=? AND day>=?", rs -> {
            special.put(rs.getObject("day", LocalDate.class), new SpecialDay(rs.getString("note"), new ArrayList<>()));
        }, shopId, today.minusDays(1));
        jdbc.query("SELECT weekday, day, opens_at, closes_at FROM yshop_store_hours_window WHERE shop_id=? ORDER BY opens_at", rs -> {
            var window = new Window(rs.getObject("opens_at", LocalTime.class), rs.getObject("closes_at", LocalTime.class));
            var day = rs.getObject("day", LocalDate.class);
            if (day == null) {
                weekly.computeIfAbsent(DayOfWeek.of(rs.getInt("weekday")), weekday -> new ArrayList<>()).add(window);
            } else if (special.containsKey(day)) {
                special.get(day).windows().add(window);
            }
        }, shopId);
        return new ShopHours(weekly, special, null);
    }

    private ActivePause activePause(long shopId) {
        return jdbc.query("""
                SELECT p.id, p.reason, p.resume_at, p.paused_by, p.paused_at, u.nickname
                FROM yshop_store_order_pause p LEFT JOIN system_users u ON u.id=p.paused_by
                WHERE p.shop_id=? AND p.active_marker=1
                """, (rs, row) -> new ActivePause(rs.getLong("id"), rs.getString("reason"),
                rs.getObject("resume_at", LocalDateTime.class), rs.getLong("paused_by"),
                rs.getObject("paused_at", LocalDateTime.class), rs.getString("nickname")), shopId)
                .stream().findFirst().orElse(null);
    }

    /** Khóa cấu hình của chi nhánh, tạo dòng trống nếu chưa có, và trả về phiên bản lịch. */
    private int lock(long shopId) {
        jdbc.update("INSERT INTO yshop_store_hours (shop_id) VALUES (?) ON DUPLICATE KEY UPDATE shop_id=shop_id", shopId);
        return jdbc.queryForObject("SELECT version FROM yshop_store_hours WHERE shop_id=? FOR UPDATE", Integer.class, shopId);
    }

    private Config config(long shopId, Instant now) {
        var stored = stored(shopId, today(now));
        var saved = jdbc.query("""
                SELECT h.weekly_enabled, h.version, h.updated_at, u.nickname
                FROM yshop_store_hours h LEFT JOIN system_users u ON u.id=h.updated_by WHERE h.shop_id=?
                """, (rs, row) -> new Saved(rs.getBoolean("weekly_enabled"), rs.getInt("version"),
                rs.getObject("updated_at", LocalDateTime.class), rs.getString("nickname")), shopId)
                .stream().findFirst().orElse(new Saved(false, 0, null, null));
        var weekly = stored.weekly().entrySet().stream()
                .map(entry -> new WeeklyHours(entry.getKey().getValue(), times(entry.getValue()))).toList();
        var specialDays = stored.specialDays().entrySet().stream()
                .map(entry -> new SpecialHours(entry.getKey().toString(), entry.getValue().note(), times(entry.getValue().windows())))
                .toList();
        return new Config(shopId, saved.version(), new Draft(saved.weeklyEnabled(), weekly, specialDays), saved.actor(),
                saved.updatedAt() == null ? null : ShopHours.epochMillis(saved.updatedAt()), load(shopId, today(now)).at(now));
    }

    private Desk desk(long shopId, Instant now) {
        var active = activePause(shopId);
        var pause = active == null || !active.inEffect(local(now)) ? null : new PauseView(active.reason(), active.actor(),
                ShopHours.epochMillis(active.pausedAt()), active.resumeAt() == null ? null : ShopHours.epochMillis(active.resumeAt()));
        return new Desk(shopId, load(shopId, today(now)).at(now), pause, now.toEpochMilli());
    }

    private static List<Times> times(List<Window> windows) {
        return windows.stream().map(window -> new Times(window.opensAt().toString(), window.closesAt().toString())).toList();
    }

    // ---- Kiểm tra dữ liệu nhập

    private static ShopHours parse(Draft draft, LocalDate today) {
        var weekly = new EnumMap<DayOfWeek, List<Window>>(DayOfWeek.class);
        for (var entry : draft.weekly()) {
            var weekday = DayOfWeek.of(entry.weekday());
            String name = ShopHours.weekdayName(weekday);
            if (weekly.put(weekday, windows(entry.windows(), name)) != null) {
                throw exception(DUPLICATE_DAY, name);
            }
        }
        if (draft.weeklyEnabled() && weekly.values().stream().allMatch(List::isEmpty)) {
            throw exception(EMPTY_WEEK);
        }
        var special = new TreeMap<LocalDate, SpecialDay>();
        for (var entry : draft.specialDays()) {
            LocalDate day;
            try {
                day = LocalDate.parse(entry.day());
            } catch (DateTimeException invalid) {
                throw exception(INVALID_DAY, entry.day());
            }
            // Cho giữ lại hôm qua, vì màn hình có thể mở từ trước nửa đêm và khung giờ hôm qua có thể còn đang chạy.
            if (day.isBefore(today.minusDays(1)) || day.isAfter(today.plusYears(1))) {
                throw exception(DAY_RANGE, ShopHours.dayName(day));
            }
            if (special.put(day, new SpecialDay(text(entry.note()), windows(entry.windows(), "ngày " + ShopHours.dayName(day)))) != null) {
                throw exception(DUPLICATE_DAY, ShopHours.dayName(day));
            }
        }
        return new ShopHours(weekly, special, null);
    }

    private static List<Window> windows(List<Times> times, String day) {
        var windows = times.stream().map(time -> new Window(LocalTime.parse(time.opensAt()), LocalTime.parse(time.closesAt()))).toList();
        if (ShopHours.overlaps(windows)) {
            throw exception(OVERLAP, day);
        }
        return windows;
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static LocalDateTime local(Instant instant) {
        return LocalDateTime.ofInstant(instant, ShopHours.VIETNAM);
    }

    private static LocalDate today(Instant now) {
        return LocalDate.ofInstant(now, ShopHours.VIETNAM);
    }

    private static Long actor() {
        Long actorId = SecurityFrameworkUtils.getLoginUserId();
        if (actorId == null) {
            throw exception(FORBIDDEN);
        }
        return actorId;
    }

    private record Saved(boolean weeklyEnabled, int version, LocalDateTime updatedAt, String actor) {}

    private record ActivePause(long id, String reason, LocalDateTime resumeAt, Long actorId, LocalDateTime pausedAt, String actor) {
        boolean inEffect(LocalDateTime now) {
            return resumeAt == null || now.isBefore(resumeAt);
        }
    }

    /** Giờ dạng HH:mm. */
    public record Times(String opensAt, String closesAt) {}

    /** {@code weekday} từ 1 (thứ Hai) tới 7 (Chủ nhật). */
    public record WeeklyHours(int weekday, List<Times> windows) {}

    /** {@code day} dạng yyyy-MM-dd. Không có khung giờ nghĩa là nghỉ cả ngày. */
    public record SpecialHours(String day, String note, List<Times> windows) {}

    /** Lịch như người quản lý nhập. Khi tắt lịch tuần, các khung giờ vẫn được giữ để bật lại. */
    public record Draft(boolean weeklyEnabled, List<WeeklyHours> weekly, List<SpecialHours> specialDays) {}

    public record Config(Long shopId, int version, Draft hours, String updatedBy, Long updatedAt, Status current) {}

    public record PauseView(String reason, String pausedBy, Long pausedAt, Long resumeAt) {}

    /** {@code now} là giờ máy chủ, để màn hình tính giờ mở lại mà không phụ thuộc đồng hồ máy tính bảng. */
    public record Desk(Long shopId, Status current, PauseView pause, Long now) {}
}
