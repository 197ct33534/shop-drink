package co.yixiang.yshop.module.product.controller.app.tablequote;

import com.fasterxml.jackson.annotation.JsonInclude;
import co.yixiang.yshop.framework.apilog.core.annotation.ApiAccessLog;
import co.yixiang.yshop.framework.common.pojo.CommonResult;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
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
@RequestMapping("/store/table")
@RequiredArgsConstructor
public class AppStoreTableQuoteController {
    private final StoreTableQuoteService quoteService;

    @PostMapping("/quote")
    @PermitAll
    @ApiAccessLog(requestEnable = false)
    public CommonResult<StoreTableQuoteService.Quote> quote(
            @Valid @RequestBody QuoteRequest request, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(quoteService.quote(request.token(), request.items(), request.voucherCode()));
    }

    public record QuoteRequest(
            @NotBlank @Size(min = 43, max = 43) String token,
            @NotEmpty @Size(max = 50) List<@NotNull @Valid ItemRequest> items,
            @Pattern(regexp = StoreTableQuoteService.VOUCHER_CODE_FORMAT, message = "Mã giảm giá không hợp lệ.")
            String voucherCode) {}

    public record ItemRequest(
            @NotNull @Positive Long productId,
            @Size(max = 128) String sku,
            @NotNull @Positive @Max(999) Integer quantity,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @Size(max = 120, message = "Ghi chú tối đa 120 ký tự.")
            @Pattern(regexp = "[^\\p{Cc}]*", message = "Ghi chú phải nằm trên một dòng.")
            String note) {
        public ItemRequest {
            if (note != null && note.codePoints().noneMatch(Character::isISOControl)) {
                note = note.strip();
                if (note.isEmpty()) {
                    note = null;
                }
            }
        }
    }
}
