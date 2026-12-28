package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskOrderQuery;
import co.yixiang.yshop.module.order.service.storeorder.SplitPaymentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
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

/** Tách tiền một đơn theo món hoặc số ly. */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order/split-payment")
@PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
public class SplitPaymentController {
    private static final String AMOUNT = "0|[1-9][0-9]{0,8}";

    private final SplitPaymentService service;

    /** Chi nhánh đã bật tách tiền. Rỗng thì màn hình không hiện nút. */
    @GetMapping("/shops")
    public CommonResult<List<GuestDeskOrderQuery.ShopChoice>> shops() {
        return success(service.shops());
    }

    @GetMapping
    public CommonResult<SplitPaymentService.Detail> detail(@RequestParam @Positive Long id,
                                                           @RequestParam(required = false) @Positive Long shopId) {
        return success(service.detail(id, shopId));
    }

    @PostMapping("/collect")
    public CommonResult<SplitPaymentService.Collected> collect(@RequestBody @Valid CollectRequest request) {
        return success(service.collect(request.id(), request.shopId(), request.lines().stream()
                        .map(line -> new SplitPaymentService.Choice(line.lineId(), line.quantity())).toList(),
                request.amount(), request.collected(), request.tendered(), PayTypeEnum.toType(request.method()), request.requestId()));
    }

    /** {@code collected} là số đã thu nhân viên đang thấy. {@code method} là cash hoặc bank_transfer. {@code tendered} là tiền khách đưa, chỉ dùng với tiền mặt. */
    public record CollectRequest(@NotNull @Positive Long id, @Positive Long shopId,
                                 @NotEmpty @Size(max = 50) List<@NotNull @Valid LineRequest> lines,
                                 @NotNull @Pattern(regexp = AMOUNT) String amount,
                                 @NotNull @Pattern(regexp = AMOUNT) String collected,
                                 @Pattern(regexp = AMOUNT, message = "Số tiền khách đưa không hợp lệ.") String tendered,
                                 @NotNull @Pattern(regexp = "cash|bank_transfer") String method,
                                 @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{22,64}") String requestId) {}

    public record LineRequest(@NotNull @Positive Long lineId, @NotNull @Positive @Max(999) Integer quantity) {}
}
