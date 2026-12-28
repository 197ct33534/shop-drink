package co.yixiang.yshop.module.order.controller.app.tableorder;

import co.yixiang.yshop.framework.apilog.core.annotation.ApiAccessLog;
import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.product.controller.app.tablequote.AppStoreTableQuoteController.ItemRequest;
import co.yixiang.yshop.module.product.controller.app.tablequote.StoreTableQuoteService;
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
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/store/table")
@RequiredArgsConstructor
public class AppGuestTableOrderController {
    private final GuestTableOrderService orderService;
    private final GuestTableVietQrService vietQrService;
    private final SimulatedVietQrWebhookService simulatedVietQrWebhook;

    @PermitAll
    @ApiAccessLog(requestEnable = false)
    @PostMapping("/orders")
    public CommonResult<GuestTableOrderService.CreatedTableOrder> create(
            @RequestBody @Valid CreateRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(orderService.create(request));
    }

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/orders/receipt")
    public CommonResult<GuestTableOrderService.OrderReceipt> receipt(
            @RequestBody ReceiptRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(orderService.getReceipt(request));
    }

    public record CreateRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String token,
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{22,64}") String requestId,
            @NotBlank @Pattern(regexp = "0|[1-9][0-9]{0,8}") String expectedTotal,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid ItemRequest> items,
            @Pattern(regexp = StoreTableQuoteService.VOUCHER_CODE_FORMAT, message = "Mã giảm giá không hợp lệ.")
            String voucherCode,
            @Positive Long policyId) {}

    public record ReceiptRequest(String orderId, String requestId) {}

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/orders/vietqr")
    public CommonResult<GuestTableVietQrService.PaymentRequest> vietQr(
            @RequestBody ReceiptRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(vietQrService.create(request));
    }

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/orders/vietqr/simulated-webhook")
    public CommonResult<SimulatedVietQrWebhookService.Result> simulatedWebhook(
            @RequestBody byte[] body,
            @RequestHeader(value = "X-Shop-Drink-Signature", required = false) String signature,
            HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(simulatedVietQrWebhook.receive(body, signature));
    }
}
