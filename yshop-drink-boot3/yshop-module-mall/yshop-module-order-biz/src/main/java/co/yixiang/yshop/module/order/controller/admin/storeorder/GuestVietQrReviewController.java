package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.module.order.service.storeorder.GuestVietQrReview;
import co.yixiang.yshop.module.order.service.storeorder.PayosPayments;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order/guest-vietqr-review")
public class GuestVietQrReviewController {
    private final GuestVietQrReview service;
    private final PayosPayments payos;

    /** Các mã payOS mãi chưa hỏi lại được. Tiền có thể đã vào mà hệ thống chưa biết. */
    @GetMapping("/unverified")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<List<PayosPayments.Unverified>> unverified(@RequestParam(required = false) @Positive Long shopId) {
        return success(payos.unverified(shopId));
    }

    /** Màn hình chỉ hiện tab kiểm tra khi quán có nhận VietQR, kèm số khoản chưa xử lý. */
    @GetMapping("/status")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestVietQrReview.Status> status() {
        return success(service.status());
    }

    @GetMapping("/item")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestVietQrReview.ReviewRow> item(@RequestParam @Positive Long id,
                                                          @RequestParam(required = false) @Positive Long shopId) {
        return success(service.item(id, shopId));
    }

    /** Đơn còn phải thu để nhận một khoản tiền. {@code number} là các chữ số đầu của số gọi món. */
    @GetMapping("/payable")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<List<GuestVietQrReview.Payable>> payable(@RequestParam(required = false) @Positive Long shopId,
                                                                 @RequestParam(required = false) @Pattern(regexp = "[0-9]{0,10}") String number) {
        return success(service.payable(shopId, number));
    }

    /** Mọi giao dịch payOS của một ngày theo giờ Việt Nam. */
    @GetMapping("/day")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestVietQrReview.Day> day(@Valid DayPage request) {
        return success(service.day(request.getShopId(), request.getDay(), request));
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<PageResult<GuestVietQrReview.ReviewRow>> list(@Valid ReviewPage request) {
        return success(service.list(request.getShopId(), request.getReviewed(), request));
    }

    @PutMapping
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestVietQrReview.Resolution> review(@RequestBody @Valid ReviewRequest request) {
        return success(service.review(request.id(), request.shopId(), request.decision()));
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ReviewPage extends PageParam {
        @Positive
        private Long shopId;
        private Boolean reviewed;
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class DayPage extends PageParam {
        @Positive
        private Long shopId;
        @NotNull
        @DateTimeFormat(pattern = "uuuu-MM-dd")
        private LocalDate day;
    }

    /**
     * {@code action} trống nghĩa là chỉ ghi chú. {@code appliedAmount} là số tính vào đơn {@code orderId}, {@code returnedAmount}
     * là số nhân viên xác nhận đã trả khách bằng {@code returnMethod}.
     */
    public record ReviewRequest(@NotNull @Positive Long id, @Positive Long shopId, @Size(max = 200) String reason,
                                @Pattern(regexp = "NOTE|APPLY|RECORDED|RETURNED") String action, @Positive Long orderId,
                                @Pattern(regexp = AMOUNT) String appliedAmount, @Pattern(regexp = AMOUNT) String returnedAmount,
                                @Pattern(regexp = "cash|bank_transfer") String returnMethod) {
        private static final String AMOUNT = "0|[1-9][0-9]{0,17}";

        GuestVietQrReview.Decision decision() {
            return new GuestVietQrReview.Decision(action == null ? GuestVietQrReview.Action.NOTE : GuestVietQrReview.Action.valueOf(action),
                    orderId, appliedAmount == null ? null : new BigDecimal(appliedAmount),
                    returnedAmount == null ? null : new BigDecimal(returnedAmount), returnMethod, reason);
        }
    }
}
