package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.PartialRefundService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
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

import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

/** Hoàn tiền từng món của đơn đã thu. Dùng chung quyền với hủy và hoàn cả đơn. */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order/partial-refund")
@PreAuthorize("@ss.hasPermission('order:store-order:guest-cancel')")
public class PartialRefundController {
    private static final String AMOUNT = "0|[1-9][0-9]{0,8}";

    private final PartialRefundService service;

    @GetMapping
    public CommonResult<PartialRefundService.Detail> detail(@RequestParam @Positive Long id,
                                                            @RequestParam(required = false) @Positive Long shopId) {
        return success(service.detail(id, shopId));
    }

    // Chỉ gọi sau khi nhân viên đã đưa hoặc chuyển tiền cho khách.
    @PostMapping
    public CommonResult<PartialRefundService.Refunded> refund(@RequestBody @Valid RefundRequest request) {
        return success(service.refund(request.id(), request.shopId(), request.paymentSeq(), request.lines().stream()
                        .map(line -> new PartialRefundService.Choice(line.lineId(), line.quantity())).toList(), request.amount(),
                request.refunded(), PayTypeEnum.toType(request.method()), request.reason(), request.requestId()));
    }

    /** {@code paymentSeq} là lần thu được hoàn của đơn tách tiền. {@code refunded} là tổng đã hoàn nhân viên đang thấy. */
    public record RefundRequest(@NotNull @Positive Long id, @Positive Long shopId, @Positive Integer paymentSeq,
                                @NotEmpty @Size(max = 50) List<@NotNull @Valid LineRequest> lines,
                                @NotNull @Pattern(regexp = AMOUNT) String amount,
                                @NotNull @Pattern(regexp = AMOUNT) String refunded,
                                @NotNull @Pattern(regexp = "cash|bank_transfer") String method,
                                @NotBlank @Size(max = 255) String reason,
                                @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{22,64}") String requestId) {}

    public record LineRequest(@NotNull @Positive Long lineId, @NotNull @Positive @Max(999) Integer quantity) {}
}
