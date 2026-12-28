package co.yixiang.yshop.module.store.service.hours;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static co.yixiang.yshop.framework.common.util.date.DateUtils.TIME_ZONE_DEFAULT;

/**
 * Lịch nhận đơn của khách tại một chi nhánh. Lớp này chỉ tính toán, luôn theo giờ Việt Nam bất kể múi giờ của máy.
 *
 * @param weekly      khung giờ theo thứ, hoặc null khi quán chưa đặt lịch tuần và nhận đơn suốt ngày
 * @param specialDays ngày nghỉ hoặc ngày có giờ riêng, thay cho lịch tuần của ngày đó
 * @param pause       lần tạm ngừng gần nhất chưa kết thúc, hoặc null
 */
public record ShopHours(Map<DayOfWeek, List<Window>> weekly, Map<LocalDate, SpecialDay> specialDays, Pause pause) {
    public static final ZoneId VIETNAM = ZoneId.of(TIME_ZONE_DEFAULT);
    /** Đủ dài để đi qua mọi ngày riêng được phép khai báo trước. */
    private static final int LOOKAHEAD_DAYS = 400;
    private static final List<Window> ALL_DAY = List.of(new Window(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT));
    private static final String[] WEEKDAYS = {"thứ Hai", "thứ Ba", "thứ Tư", "thứ Năm", "thứ Sáu", "thứ Bảy", "Chủ nhật"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM");

    public Status at(Instant instant) {
        var now = LocalDateTime.ofInstant(instant, VIETNAM);
        // Tạm ngừng được xét trước: nếu nhân viên chưa chọn giờ mở lại thì không được hứa giờ mở theo lịch.
        if (pause != null && (pause.resumeAt() == null || now.isBefore(pause.resumeAt()))) {
            return closed(State.PAUSED, "Quán đang tạm ngừng nhận đơn" + because(pause.reason()),
                    pause.resumeAt() == null ? null : nextOpening(pause.resumeAt()), now);
        }
        if (openAt(now)) {
            return new Status(State.OPEN, null, null);
        }
        var special = specialDays.get(now.toLocalDate());
        String note = because(special == null ? null : special.note());
        return windows(now.toLocalDate()).isEmpty()
                ? closed(State.DAY_OFF, "Hôm nay quán nghỉ" + note, nextOpening(now), now)
                : closed(State.OUTSIDE_HOURS, "Quán đang ngoài giờ nhận đơn" + note, nextOpening(now), now);
    }

    /** Các khung trong một ngày có chồng lên nhau không. Khung qua nửa đêm chỉ được là khung cuối của ngày. */
    public static boolean overlaps(List<Window> windows) {
        var sorted = windows.stream().sorted((a, b) -> a.opensAt().compareTo(b.opensAt())).toList();
        for (int i = 1; i < sorted.size(); i++) {
            var previous = sorted.get(i - 1);
            if (previous.closesNextDay() || previous.closesAt().isAfter(sorted.get(i).opensAt())) {
                return true;
            }
        }
        return false;
    }

    private boolean openAt(LocalDateTime time) {
        // Một khung dài tối đa 24 giờ, nên chỉ hôm nay và hôm trước có thể còn mở.
        var today = time.toLocalDate();
        return covers(today, time) || covers(today.minusDays(1), time);
    }

    private boolean covers(LocalDate day, LocalDateTime time) {
        return windows(day).stream().anyMatch(window ->
                !time.isBefore(day.atTime(window.opensAt())) && time.isBefore(window.end(day)));
    }

    private List<Window> windows(LocalDate day) {
        var special = specialDays.get(day);
        if (special != null) {
            return special.windows();
        }
        return weekly == null ? ALL_DAY : weekly.getOrDefault(day.getDayOfWeek(), List.of());
    }

    private LocalDateTime nextOpening(LocalDateTime from) {
        if (openAt(from)) {
            return from;
        }
        for (int i = 0; i <= LOOKAHEAD_DAYS; i++) {
            var day = from.toLocalDate().plusDays(i);
            var next = windows(day).stream().map(window -> day.atTime(window.opensAt()))
                    .filter(start -> start.isAfter(from)).min(LocalDateTime::compareTo);
            if (next.isPresent()) {
                return next.get();
            }
        }
        return null;
    }

    private static Status closed(State state, String text, LocalDateTime reopens, LocalDateTime now) {
        return new Status(state, text + (reopens == null ? ". Vui lòng hỏi nhân viên."
                : ". Nhận đơn lại lúc " + describe(reopens, now.toLocalDate()) + "."),
                reopens == null ? null : epochMillis(reopens));
    }

    private static String because(String reason) {
        return reason == null || reason.isBlank() ? "" : " (" + reason.strip() + ")";
    }

    private static String describe(LocalDateTime time, LocalDate today) {
        var day = time.toLocalDate();
        String name = day.equals(today) ? "hôm nay" : day.equals(today.plusDays(1)) ? "ngày mai"
                : weekdayName(day.getDayOfWeek()) + ", " + dayName(day);
        return TIME.format(time) + " " + name;
    }

    static String weekdayName(DayOfWeek weekday) {
        return WEEKDAYS[weekday.getValue() - 1];
    }

    static String dayName(LocalDate day) {
        return DAY.format(day);
    }

    static long epochMillis(LocalDateTime time) {
        return time.atZone(VIETNAM).toInstant().toEpochMilli();
    }

    public enum State { OPEN, OUTSIDE_HOURS, DAY_OFF, PAUSED }

    /** Giờ đóng nhỏ hơn hoặc bằng giờ mở nghĩa là đóng vào hôm sau. Hai giờ bằng nhau là mở trọn 24 giờ. */
    public record Window(LocalTime opensAt, LocalTime closesAt) {
        boolean closesNextDay() {
            return !closesAt.isAfter(opensAt);
        }

        LocalDateTime end(LocalDate day) {
            return (closesNextDay() ? day.plusDays(1) : day).atTime(closesAt);
        }
    }

    /** Danh sách khung trống nghĩa là nghỉ cả ngày. */
    public record SpecialDay(String note, List<Window> windows) {}

    public record Pause(String reason, LocalDateTime resumeAt) {}

    /**
     * @param message   câu khách sẽ thấy, để trống khi đang nhận đơn
     * @param reopensAt lần nhận đơn kế tiếp tính bằng mili giây, để trống khi đang nhận đơn hoặc chưa biết
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Status(State state, String message, Long reopensAt) {}
}
