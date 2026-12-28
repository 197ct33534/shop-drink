package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.order.service.storeorder.CounterOrderService;
import co.yixiang.yshop.module.product.controller.app.tablequote.AppStoreTableQuoteController.ItemRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order")
public class CounterOrderController {
    private static final String SERVICE_MODES = CounterOrderService.DINE_IN + "|" + CounterOrderService.PICKUP;

    private final CounterOrderService orders;

    @PostMapping("/counter-quote")
    @PreAuthorize("@ss.hasPermission('order:store-order:counter-create')")
    public CommonResult<CounterOrderService.CounterQuote> quote(@RequestBody @Valid QuoteRequest request) {
        return success(orders.quote(request.shopId(), request.serviceMode(), request.tableId(), request.items()));
    }

    @PostMapping("/counter-create")
    @PreAuthorize("@ss.hasPermission('order:store-order:counter-create')")
    public CommonResult<CounterOrderService.CounterOrder> create(@RequestBody @Valid CreateRequest request) {
        return success(orders.create(request.shopId(), request.serviceMode(), request.tableId(), request.items(),
                request.requestId(), request.expectedTotal()));
    }

    public record QuoteRequest(
            @Positive Long shopId,
            @NotNull @Pattern(regexp = SERVICE_MODES, message = "Chọn tại bàn hoặc mang đi.") String serviceMode,
            @Positive Long tableId,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid ItemRequest> items) {}

    public record CreateRequest(
            @Positive Long shopId,
            @NotNull @Pattern(regexp = SERVICE_MODES, message = "Chọn tại bàn hoặc mang đi.") String serviceMode,
            @Positive Long tableId,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid ItemRequest> items,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{22,64}") String requestId,
            @NotBlank @Pattern(regexp = "0|[1-9][0-9]{0,8}") String expectedTotal) {}
}
