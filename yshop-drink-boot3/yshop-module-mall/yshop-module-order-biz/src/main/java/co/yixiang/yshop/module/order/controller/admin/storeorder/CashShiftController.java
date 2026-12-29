package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.module.order.service.storeorder.CashShiftService;
import co.yixiang.yshop.module.order.service.storeorder.OrderSlipService;
import co.yixiang.yshop.module.order.service.storeorder.TableSlipService;
import jakarta.validation.Valid;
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

/** Ca bán hàng và phiếu tính tiền. Dùng chung quyền thu tiền tại quầy. */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order")
@PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
public class CashShiftController {
    private static final String AMOUNT = "0|[1-9][0-9]{0,8}";
    private static final String ONE_LINE = "[^\\p{Cc}]*";

    private final CashShiftService shifts;
    private final OrderSlipService slips;
    private final TableSlipService tableSlips;

    @GetMapping("/cash-shift/current")
    public CommonResult<CashShiftService.Current> current(@RequestParam(required = false) @Positive Long shopId) {
        return success(shifts.current(shopId));
    }

    @GetMapping("/cash-shift/history")
    public CommonResult<PageResult<CashShiftService.Report>> history(@RequestParam(required = false) @Positive Long shopId,
                                                                     @Valid PageParam page) {
        return success(shifts.history(shopId, page));
    }

    @PostMapping("/cash-shift/open")
    public CommonResult<CashShiftService.Report> open(@RequestBody @Valid OpenRequest request) {
        return success(shifts.open(request.shopId(), request.openingCash()));
    }

    @PostMapping("/cash-shift/movement")
    public CommonResult<CashShiftService.Report> move(@RequestBody @Valid MovementRequest request) {
        return success(shifts.move(request.shiftId(), request.shopId(), CashShiftService.Direction.valueOf(request.direction()),
                request.amount(), request.reason(), request.requestId()));
    }

    @PostMapping("/cash-shift/close")
    public CommonResult<CashShiftService.Report> close(@RequestBody @Valid CloseRequest request) {
        return success(shifts.close(request.shiftId(), request.shopId(), request.countedCash(), request.expectedCash(), request.note()));
    }

    @PostMapping("/order-slip/print")
    public CommonResult<OrderSlipService.Slip> print(@RequestBody @Valid PrintRequest request) {
        return success(slips.print(request.id(), request.shopId(), request.paymentSeq()));
    }

    /** Một phiếu cho nhiều đơn của cùng một bàn. */
    @PostMapping("/order-slip/print-table")
    public CommonResult<TableSlipService.Slip> printTable(@RequestBody @Valid PrintTableRequest request) {
        return success(tableSlips.print(request.shopId(), request.tableId(), request.orderIds()));
    }

    public record OpenRequest(@Positive Long shopId,
                              @NotNull @Pattern(regexp = AMOUNT, message = "Tiền đầu ca không hợp lệ.") String openingCash) {}

    public record MovementRequest(@NotNull @Positive Long shiftId, @Positive Long shopId,
                                  @NotNull @Pattern(regexp = "IN|OUT") String direction,
                                  @NotNull @Pattern(regexp = "[1-9][0-9]{0,8}", message = "Số tiền không hợp lệ.") String amount,
                                  @NotBlank(message = "Vui lòng nhập lý do.") @Size(max = 255) @Pattern(regexp = ONE_LINE) String reason,
                                  @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{22,64}") String requestId) {}

    public record CloseRequest(@NotNull @Positive Long shiftId, @Positive Long shopId,
                               @NotNull @Pattern(regexp = AMOUNT, message = "Tiền đếm được không hợp lệ.") String countedCash,
                               @NotNull @Pattern(regexp = "0|-?[1-9][0-9]{0,17}") String expectedCash,
                               @Size(max = 255) @Pattern(regexp = ONE_LINE) String note) {}

    /** {@code paymentSeq} để trống khi in cả đơn, hoặc là số thứ tự lần thu khi in phần của một khách. */
    public record PrintRequest(@NotNull @Positive Long id, @Positive Long shopId, @Positive Integer paymentSeq) {}

    public record PrintTableRequest(@Positive Long shopId, @NotNull @Positive Long tableId,
                                    @NotEmpty @Size(max = 200) List<@NotNull @Positive Long> orderIds) {}
}
