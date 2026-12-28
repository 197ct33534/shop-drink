package co.yixiang.yshop.module.store.service.hours;

import co.yixiang.yshop.module.store.service.hours.ShopHours.Pause;
import co.yixiang.yshop.module.store.service.hours.ShopHours.SpecialDay;
import co.yixiang.yshop.module.store.service.hours.ShopHours.State;
import co.yixiang.yshop.module.store.service.hours.ShopHours.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

import static co.yixiang.yshop.module.store.service.hours.ShopHours.State.DAY_OFF;
import static co.yixiang.yshop.module.store.service.hours.ShopHours.State.OPEN;
import static co.yixiang.yshop.module.store.service.hours.ShopHours.State.OUTSIDE_HOURS;
import static co.yixiang.yshop.module.store.service.hours.ShopHours.State.PAUSED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 04/01/2027 là thứ Hai. */
class ShopHoursTest {
    private static final Map<LocalDate, SpecialDay> NO_SPECIAL = Map.of();
    private final TimeZone machineZone = TimeZone.getDefault();

    @AfterEach
    void restoreZone() {
        TimeZone.setDefault(machineZone);
    }

    @Test
    void anUnconfiguredShopIsAlwaysOpen() {
        var hours = new ShopHours(null, NO_SPECIAL, null);
        for (String time : List.of("2027-01-04T00:00", "2027-01-04T03:15", "2027-01-04T23:59:59")) {
            check(hours, time, OPEN, null);
        }
    }

    @Test
    void opensAndClosesOnTheMinute() {
        var hours = daily("07:00-22:00");
        check(hours, "2027-01-04T06:59:59", OUTSIDE_HOURS, "2027-01-04T07:00");
        check(hours, "2027-01-04T07:00", OPEN, null);
        check(hours, "2027-01-04T21:59:59", OPEN, null);
        check(hours, "2027-01-04T22:00", OUTSIDE_HOURS, "2027-01-05T07:00");
    }

    @Test
    void usesVietnamTimeOnAnyMachine() {
        for (String zone : List.of("UTC", "America/Los_Angeles", "Asia/Tokyo")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone));
            // 00:00 UTC là 07:00 tại Việt Nam.
            assertEquals(OPEN, daily("07:00-22:00").at(Instant.parse("2027-01-04T00:00:00Z")).state(), zone);
            var early = daily("07:00-22:00").at(Instant.parse("2027-01-03T23:59:59Z"));
            assertEquals(OUTSIDE_HOURS, early.state(), zone);
            assertEquals(Instant.parse("2027-01-04T00:00:00Z").toEpochMilli(), early.reopensAt(), zone);
            assertTrue(early.message().endsWith("lúc 07:00 hôm nay."), early.message());
        }
    }

    @Test
    void anOvernightWindowBelongsToTheDayItOpens() {
        // Chỉ mở thứ Bảy từ 18:00 tới 02:00 sáng Chủ nhật.
        var hours = weekly(DayOfWeek.SATURDAY, "18:00-02:00");
        check(hours, "2027-01-09T01:00", OUTSIDE_HOURS, "2027-01-09T18:00");
        check(hours, "2027-01-09T18:00", OPEN, null);
        check(hours, "2027-01-10T00:00", OPEN, null);
        check(hours, "2027-01-10T01:59:59", OPEN, null);
        check(hours, "2027-01-10T02:00", DAY_OFF, "2027-01-16T18:00");
    }

    @Test
    void closingAtMidnightAndOpenAllDay() {
        check(daily("07:00-00:00"), "2027-01-04T23:59:59", OPEN, null);
        check(daily("07:00-00:00"), "2027-01-05T00:00", OUTSIDE_HOURS, "2027-01-05T07:00");
        var fullDay = weekly(DayOfWeek.MONDAY, "07:00-07:00");
        check(fullDay, "2027-01-04T07:00", OPEN, null);
        check(fullDay, "2027-01-05T06:59:59", OPEN, null);
        check(fullDay, "2027-01-05T07:00", DAY_OFF, "2027-01-11T07:00");
    }

    @Test
    void aDayOffDoesNotCutTheWindowOfTheDayBefore() {
        // Mở 18:00 tới 02:00 mỗi ngày, nghỉ ngày 05/01. Khung của 04/01 tràn sang rạng sáng 05/01.
        var hours = new ShopHours(everyDay("18:00-02:00"), Map.of(LocalDate.parse("2027-01-05"), new SpecialDay(null, List.of())), null);
        check(hours, "2027-01-05T01:59:59", OPEN, null);
        check(hours, "2027-01-05T02:00", DAY_OFF, "2027-01-06T18:00");
        check(hours, "2027-01-05T19:00", DAY_OFF, "2027-01-06T18:00");
        // Rạng sáng 06/01 không có khung nào tràn sang, vì hôm trước nghỉ.
        check(hours, "2027-01-06T01:00", OUTSIDE_HOURS, "2027-01-06T18:00");
    }

    @Test
    void specialDaysReplaceTheWeek() {
        var hours = new ShopHours(everyDay("07:00-22:00"), Map.of(
                LocalDate.parse("2027-01-05"), new SpecialDay("Tất niên", windows("07:00-12:00")),
                LocalDate.parse("2027-01-06"), new SpecialDay("Nghỉ Tết", List.of()),
                LocalDate.parse("2027-01-07"), new SpecialDay("Nghỉ Tết", List.of())), null);
        check(hours, "2027-01-05T11:59", OPEN, null);
        check(hours, "2027-01-05T12:00", OUTSIDE_HOURS, "2027-01-08T07:00");
        check(hours, "2027-01-06T10:00", DAY_OFF, "2027-01-08T07:00");
        assertEquals("Hôm nay quán nghỉ (Nghỉ Tết). Nhận đơn lại lúc 07:00 thứ Sáu, 08/01.",
                hours.at(vietnam("2027-01-06T10:00")).message());
        assertEquals("Quán đang ngoài giờ nhận đơn (Tất niên). Nhận đơn lại lúc 07:00 thứ Sáu, 08/01.",
                hours.at(vietnam("2027-01-05T12:00")).message());
    }

    @Test
    void aDayOffWorksWithoutAWeeklySchedule() {
        var hours = new ShopHours(null, Map.of(LocalDate.parse("2027-01-05"), new SpecialDay(null, List.of())), null);
        check(hours, "2027-01-04T23:59:59", OPEN, null);
        check(hours, "2027-01-05T00:00", DAY_OFF, "2027-01-06T00:00");
        check(hours, "2027-01-06T00:00", OPEN, null);
    }

    @Test
    void severalWindowsInADay() {
        var hours = daily("06:30-11:00", "11:00-13:30", "17:00-21:00");
        check(hours, "2027-01-04T11:00", OPEN, null);
        check(hours, "2027-01-04T13:30", OUTSIDE_HOURS, "2027-01-04T17:00");
        check(hours, "2027-01-04T17:00", OPEN, null);
        check(hours, "2027-01-04T21:00", OUTSIDE_HOURS, "2027-01-05T06:30");
    }

    @Test
    void aPauseEndsByItself() {
        var hours = new ShopHours(everyDay("07:00-22:00"), NO_SPECIAL, new Pause("Máy xay hỏng", LocalDateTime.parse("2027-01-04T15:30")));
        check(hours, "2027-01-04T15:29:59", PAUSED, "2027-01-04T15:30");
        assertEquals("Quán đang tạm ngừng nhận đơn (Máy xay hỏng). Nhận đơn lại lúc 15:30 hôm nay.",
                hours.at(vietnam("2027-01-04T15:00")).message());
        check(hours, "2027-01-04T15:30", OPEN, null);
        check(hours, "2027-01-04T22:00", OUTSIDE_HOURS, "2027-01-05T07:00");
    }

    @Test
    void aPauseNeverPromisesATimeWhenTheShopIsClosed() {
        // Hết tạm ngừng sau giờ đóng cửa: khách phải chờ tới sáng hôm sau.
        var late = new ShopHours(everyDay("07:00-22:00"), NO_SPECIAL, new Pause("Đông khách", LocalDateTime.parse("2027-01-04T22:30")));
        check(late, "2027-01-04T21:45", PAUSED, "2027-01-05T07:00");
        // Chưa hẹn giờ mở lại thì không nói theo lịch, kể cả ngoài giờ bán.
        var open = new ShopHours(everyDay("07:00-22:00"), NO_SPECIAL, new Pause("Đông khách", null));
        for (String time : List.of("2027-01-04T10:00", "2027-01-04T23:00", "2027-02-04T10:00")) {
            check(open, time, PAUSED, null);
            assertTrue(open.at(vietnam(time)).message().endsWith("Vui lòng hỏi nhân viên."));
        }
    }

    @Test
    void saysNothingAboutReopeningWhenThereIsNoNextDay() {
        var hours = new ShopHours(Map.of(), NO_SPECIAL, null);
        check(hours, "2027-01-04T10:00", DAY_OFF, null);
        assertEquals("Hôm nay quán nghỉ. Vui lòng hỏi nhân viên.", hours.at(vietnam("2027-01-04T10:00")).message());
    }

    @Test
    void namesTheReopeningDay() {
        var hours = weekly(DayOfWeek.SUNDAY, "08:00-12:00");
        assertTrue(hours.at(vietnam("2027-01-09T10:00")).message().endsWith("lúc 08:00 ngày mai."));
        assertTrue(hours.at(vietnam("2027-01-10T12:00")).message().endsWith("lúc 08:00 Chủ nhật, 17/01."));
    }

    @Test
    void findsOverlappingWindows() {
        assertFalse(ShopHours.overlaps(windows()));
        assertFalse(ShopHours.overlaps(windows("11:00-13:00", "07:00-11:00")));
        assertFalse(ShopHours.overlaps(windows("07:00-11:00", "18:00-02:00")));
        assertTrue(ShopHours.overlaps(windows("07:00-11:01", "11:00-13:00")));
        assertTrue(ShopHours.overlaps(windows("07:00-11:00", "07:00-12:00")));
        assertTrue(ShopHours.overlaps(windows("07:00-02:00", "18:00-20:00")));
        assertTrue(ShopHours.overlaps(windows("00:00-00:00", "18:00-20:00")));
    }

    private static void check(ShopHours hours, String time, State state, String reopens) {
        var status = hours.at(vietnam(time));
        assertEquals(state, status.state(), time);
        if (reopens == null) {
            assertNull(status.reopensAt(), time);
        } else {
            assertEquals(vietnam(reopens).toEpochMilli(), status.reopensAt(), time);
        }
        assertEquals(state == OPEN, status.message() == null, time);
    }

    private static Instant vietnam(String time) {
        return LocalDateTime.parse(time).atZone(ShopHours.VIETNAM).toInstant();
    }

    private static ShopHours daily(String... windows) {
        return new ShopHours(everyDay(windows), NO_SPECIAL, null);
    }

    private static ShopHours weekly(DayOfWeek day, String... windows) {
        return new ShopHours(Map.of(day, windows(windows)), NO_SPECIAL, null);
    }

    private static Map<DayOfWeek, List<Window>> everyDay(String... windows) {
        var week = new EnumMap<DayOfWeek, List<Window>>(DayOfWeek.class);
        for (var day : DayOfWeek.values()) {
            week.put(day, windows(windows));
        }
        return week;
    }

    private static List<Window> windows(String... values) {
        return Arrays.stream(values).map(value -> value.split("-"))
                .map(pair -> new Window(LocalTime.parse(pair[0]), LocalTime.parse(pair[1]))).toList();
    }
}
