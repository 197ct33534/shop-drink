package co.yixiang.yshop.module.store.controller.admin.policy;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.store.service.policy.ShopPolicyService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

/** Quản lý công bố thông tin người bán và chính sách cho khách đặt món. */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/policy")
public class ShopPolicyController {
    private static final String ONE_LINE = "[^\\p{Cc}]*";

    private final ShopPolicyService policies;

    @GetMapping("/config")
    @PreAuthorize("@ss.hasPermission('store:shop:query')")
    public CommonResult<ShopPolicyService.Config> config(@RequestParam @Positive Long shopId) {
        return success(policies.config(shopId));
    }

    @PostMapping("/publish")
    @PreAuthorize("@ss.hasPermission('store:shop:update')")
    public CommonResult<ShopPolicyService.Policy> publish(@RequestBody @Valid PublishRequest request) {
        return success(policies.publish(request.shopId(), request.revision(), new ShopPolicyService.Content(
                request.sellerName(), request.sellerAddress(), request.registrationNo(), request.phone(), request.email(),
                request.platformNotice(), request.paymentTerms(), request.refundTerms(), request.mutualTerms(),
                request.complaintTerms(), request.privacyTerms())));
    }

    /** {@code revision} là bản người sửa đang thấy, 0 khi chưa công bố lần nào. */
    public record PublishRequest(
            @NotNull @Positive Long shopId,
            @NotNull @PositiveOrZero Integer revision,
            @NotBlank(message = "Vui lòng nhập tên người bán.") @Size(max = 150) @Pattern(regexp = ONE_LINE) String sellerName,
            @NotBlank(message = "Vui lòng nhập địa chỉ.") @Size(max = 255) @Pattern(regexp = ONE_LINE) String sellerAddress,
            @Size(max = 60) @Pattern(regexp = ONE_LINE) String registrationNo,
            @NotBlank(message = "Vui lòng nhập số điện thoại.")
            @Pattern(regexp = "[0-9+() .-]{8,20}", message = "Số điện thoại không hợp lệ.") String phone,
            @Size(max = 120) @Email(message = "Email không hợp lệ.") String email,
            @Size(max = 120) @Pattern(regexp = ONE_LINE) String platformNotice,
            @NotBlank(message = "Vui lòng nhập phần Giá và thanh toán.") @Size(max = 4000) String paymentTerms,
            @NotBlank(message = "Vui lòng nhập phần Hủy đơn và hoàn tiền.") @Size(max = 4000) String refundTerms,
            @NotBlank(message = "Vui lòng nhập phần Quyền và nghĩa vụ.") @Size(max = 4000) String mutualTerms,
            @NotBlank(message = "Vui lòng nhập phần Phản ánh và khiếu nại.") @Size(max = 4000) String complaintTerms,
            @NotBlank(message = "Vui lòng nhập phần Dữ liệu cá nhân.") @Size(max = 4000) String privacyTerms) {}
}
