package co.yixiang.yshop.module.order.controller.app.tableorder;

import co.yixiang.yshop.framework.apilog.core.annotation.ApiAccessLog;
import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.product.controller.app.tablequote.AppStoreTableQuoteController.ItemRequest;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/store/delivery")
@RequiredArgsConstructor
public class AppGuestDeliveryOrderController {
    private final GuestTableOrderService orders;
    private final GuestTableVietQrService vietQr;

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/orders/quote")
    public CommonResult<GuestTableOrderService.DeliveryCart> quote(
            @RequestBody @Valid QuoteRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(orders.quoteDelivery(request));
    }

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/orders")
    public CommonResult<GuestTableOrderService.CreatedOrder> create(
            @RequestBody @Valid CreateRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(orders.createDelivery(request));
    }

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/orders/receipt")
    public CommonResult<GuestTableOrderService.DeliveryReceipt> receipt(
            @RequestBody AppGuestTableOrderController.ReceiptRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(orders.getDeliveryReceipt(request));
    }

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/orders/vietqr")
    public CommonResult<GuestTableVietQrService.PaymentRequest> vietQr(
            @RequestBody AppGuestTableOrderController.ReceiptRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(vietQr.createDelivery(request));
    }

    public record QuoteRequest(
            @NotNull @Positive Integer shopId,
            @NotBlank @Pattern(regexp = "[a-z0-9-]{1,48}") String destinationId,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid ItemRequest> items) {}

    public record CreateRequest(
            @NotNull @Positive Integer shopId,
            @NotBlank @Pattern(regexp = "[a-z0-9-]{1,48}") String destinationId,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{22,64}") String requestId,
            @NotBlank @Pattern(regexp = "0|[1-9][0-9]{0,8}") String expectedTotal,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid ItemRequest> items,
            @Positive Long policyId) {}
}
