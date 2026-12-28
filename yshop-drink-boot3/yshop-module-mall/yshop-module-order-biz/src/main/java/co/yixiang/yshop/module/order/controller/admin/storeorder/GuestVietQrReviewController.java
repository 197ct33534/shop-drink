package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.module.order.service.storeorder.GuestVietQrReview;
import co.yixiang.yshop.module.order.service.storeorder.PayosChannels;
import co.yixiang.yshop.module.order.service.storeorder.PayosPayments;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order/guest-vietqr-review")
public class GuestVietQrReviewController {
    private final GuestVietQrReview service;
    private final PayosChannels channels;
    private final PayosPayments payos;

    /** Các mã payOS mãi chưa hỏi lại được. Tiền có thể đã vào mà hệ thống chưa biết. */
    @GetMapping("/unverified")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<List<PayosPayments.Unverified>> unverified(@RequestParam(required = false) @Positive Long shopId) {
        return success(payos.unverified(shopId));
    }

    /** payos, simulated hoặc off. Màn hình chỉ hiện tab kiểm tra khi quán có nhận VietQR. */
    @GetMapping("/mode")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<String> mode() {
        return success(channels.mode());
    }

    @GetMapping
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<PageResult<GuestVietQrReview.ReviewRow>> list(@Valid ReviewPage request) {
        return success(service.list(request.getShopId(), request.getReviewed(), request));
    }

    @PutMapping
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestVietQrReview.Resolution> review(@RequestBody @Valid ReviewRequest request) {
        return success(service.review(request.id(), request.shopId(), request.reason()));
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ReviewPage extends PageParam {
        @Positive
        private Long shopId;
        private Boolean reviewed;
    }

    public record ReviewRequest(@NotNull @Positive Long id, @Positive Long shopId,
                                @NotBlank @Size(max = 200) String reason) {}
}
