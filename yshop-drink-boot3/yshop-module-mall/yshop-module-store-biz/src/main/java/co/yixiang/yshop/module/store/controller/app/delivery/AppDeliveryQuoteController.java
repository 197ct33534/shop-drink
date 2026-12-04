package co.yixiang.yshop.module.store.controller.app.delivery;

import co.yixiang.yshop.framework.apilog.core.annotation.ApiAccessLog;
import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.store.service.delivery.DeliveryQuoteService;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/store/delivery")
@RequiredArgsConstructor
public class AppDeliveryQuoteController {
    private final DeliveryQuoteService quotes;

    @PermitAll
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    @PostMapping("/quote")
    public CommonResult<DeliveryQuoteService.Quote> quote(@Valid @RequestBody QuoteRequest request,
                                                         HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(quotes.quote(request.shopId(), request.destinationId()));
    }

    public record QuoteRequest(@NotNull @Positive Integer shopId,
                               @NotNull @Pattern(regexp = "[a-z0-9-]{1,48}") String destinationId) {}
}
