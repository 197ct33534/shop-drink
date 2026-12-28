package co.yixiang.yshop.module.store.controller.admin.hours;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.store.service.hours.ShopHours;
import co.yixiang.yshop.module.store.service.hours.ShopHoursService;
import co.yixiang.yshop.module.store.service.hours.ShopHoursService.Draft;
import co.yixiang.yshop.module.store.service.hours.ShopHoursService.SpecialHours;
import co.yixiang.yshop.module.store.service.hours.ShopHoursService.Times;
import co.yixiang.yshop.module.store.service.hours.ShopHoursService.WeeklyHours;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/hours")
public class ShopHoursController {
    private static final String TIME = "([01][0-9]|2[0-3]):[0-5][0-9]";
    private static final String ONE_LINE = "[^\\p{Cc}]*";
    // Trong vòng vài nghìn năm, để số quá lớn không làm hỏng phép tính ngày.
    private static final long MAX_EPOCH_MILLIS = 99_999_999_999_999L;

    private final ShopHoursService hours;

    @GetMapping("/config")
    @PreAuthorize("@ss.hasPermission('store:shop:query')")
    public CommonResult<ShopHoursService.Config> config(@RequestParam @Positive Long shopId) {
        return success(hours.config(shopId));
    }

    @PutMapping("/config")
    @PreAuthorize("@ss.hasPermission('store:shop:update')")
    public CommonResult<ShopHoursService.Config> save(@RequestBody @Valid SaveRequest request) {
        return success(hours.save(request.shopId(), request.version(), request.hours().draft()));
    }

    @PostMapping("/preview")
    @PreAuthorize("@ss.hasPermission('store:shop:query')")
    public CommonResult<ShopHours.Status> preview(@RequestBody @Valid PreviewRequest request) {
        return success(hours.preview(request.shopId(), request.hours().draft(),
                request.at() == null ? Instant.now() : Instant.ofEpochMilli(request.at())));
    }

    // Người đứng quầy tạm ngừng và mở lại, không cần quyền sửa chi nhánh.
    @GetMapping("/desk")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<ShopHoursService.Desk> desk(@RequestParam @Positive Long shopId) {
        return success(hours.desk(shopId));
    }

    @PutMapping("/pause")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<ShopHoursService.Desk> pause(@RequestBody @Valid PauseRequest request) {
        return success(hours.pause(request.shopId(), request.reason(),
                request.resumeAt() == null ? null : Instant.ofEpochMilli(request.resumeAt())));
    }

    @PutMapping("/resume")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<ShopHoursService.Desk> resume(@RequestBody @Valid ResumeRequest request) {
        return success(hours.resume(request.shopId()));
    }

    public record SaveRequest(@NotNull @Positive Long shopId, @NotNull @PositiveOrZero Integer version,
                              @NotNull @Valid HoursRequest hours) {}

    public record PreviewRequest(@NotNull @Positive Long shopId, @NotNull @Valid HoursRequest hours,
                                 @PositiveOrZero @Max(MAX_EPOCH_MILLIS) Long at) {}

    public record HoursRequest(
            @NotNull Boolean weeklyEnabled,
            @NotNull @Size(max = 7) List<@NotNull @Valid WeeklyRequest> weekly,
            @NotNull @Size(max = 60, message = "Tối đa 60 ngày nghỉ hoặc giờ riêng.") List<@NotNull @Valid SpecialRequest> specialDays) {
        Draft draft() {
            return new Draft(weeklyEnabled,
                    weekly.stream().map(day -> new WeeklyHours(day.weekday(), times(day.windows()))).toList(),
                    specialDays.stream().map(day -> new SpecialHours(day.day(), day.note(), times(day.windows()))).toList());
        }

        private static List<Times> times(List<TimesRequest> windows) {
            return windows.stream().map(window -> new Times(window.opensAt(), window.closesAt())).toList();
        }
    }

    public record WeeklyRequest(@NotNull @Min(1) @Max(7) Integer weekday,
                                @NotNull @Size(max = 6, message = "Tối đa 6 khung giờ mỗi ngày.") List<@NotNull @Valid TimesRequest> windows) {}

    public record SpecialRequest(
            @NotNull @Pattern(regexp = "[0-9]{4}-[0-9]{2}-[0-9]{2}", message = "Vui lòng chọn ngày.") String day,
            @Size(max = 120, message = "Ghi chú tối đa 120 ký tự.") @Pattern(regexp = ONE_LINE, message = "Ghi chú phải nằm trên một dòng.") String note,
            @NotNull @Size(max = 6, message = "Tối đa 6 khung giờ mỗi ngày.") List<@NotNull @Valid TimesRequest> windows) {}

    public record TimesRequest(@NotNull @Pattern(regexp = TIME, message = "Giờ mở không hợp lệ.") String opensAt,
                               @NotNull @Pattern(regexp = TIME, message = "Giờ đóng không hợp lệ.") String closesAt) {}

    public record PauseRequest(
            @NotNull @Positive Long shopId,
            @NotBlank(message = "Vui lòng nhập lý do.") @Size(max = 120, message = "Lý do tối đa 120 ký tự.")
            @Pattern(regexp = ONE_LINE, message = "Lý do phải nằm trên một dòng.") String reason,
            @PositiveOrZero @Max(MAX_EPOCH_MILLIS) Long resumeAt) {}

    public record ResumeRequest(@NotNull @Positive Long shopId) {}
}
