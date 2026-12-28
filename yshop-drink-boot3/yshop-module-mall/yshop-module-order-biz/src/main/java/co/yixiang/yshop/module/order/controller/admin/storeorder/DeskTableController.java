package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.DeskTableQuery;
import co.yixiang.yshop.module.order.service.storeorder.DeskTableService;
import jakarta.validation.Valid;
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

/** Sơ đồ bàn, chuyển và gộp bàn, dọn bàn, thu chung cả bàn. */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order/desk-tables")
public class DeskTableController {
    private static final String REQUEST_ID = "[A-Za-z0-9_-]{22,64}";
    // Tổng của nhiều đơn, nên cho nhiều chữ số hơn một đơn.
    private static final String AMOUNT = "0|[1-9][0-9]{0,11}";
    private static final int MAX_ORDERS = 200;

    private final DeskTableQuery query;
    private final DeskTableService service;

    @GetMapping
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<List<DeskTableQuery.Table>> tables(@RequestParam(required = false) @Positive Long shopId) {
        return success(query.tables(shopId));
    }

    @GetMapping("/detail")
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<DeskTableQuery.Detail> detail(@RequestParam(required = false) @Positive Long shopId,
                                                      @RequestParam @Positive Long tableId) {
        return success(query.detail(shopId, tableId));
    }

    @PostMapping("/move")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<DeskTableService.Moved> move(@RequestBody @Valid MoveRequest request) {
        return success(service.move(request.shopId(), request.fromTableId(), request.toTableId(), request.seenOrderIds(),
                request.orderIds(), Boolean.TRUE.equals(request.merge()), request.requestId()));
    }

    @PostMapping("/clear")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<Boolean> clear(@RequestBody @Valid ClearRequest request) {
        service.clear(request.shopId(), request.tableId(), request.seenOrderIds());
        return success(true);
    }

    @PostMapping("/collect")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<DeskTableService.Collected> collect(@RequestBody @Valid CollectRequest request) {
        return success(service.collect(request.shopId(), request.tableId(), request.orderIds(), request.amount(),
                request.tendered(), PayTypeEnum.toType(request.method()), request.requestId()));
    }

    /** {@code seenOrderIds} là mọi đơn nhân viên đang thấy ở bàn. {@code orderIds} trống nghĩa là chuyển cả bàn. */
    public record MoveRequest(@Positive Long shopId, @NotNull @Positive Long fromTableId, @NotNull @Positive Long toTableId,
                              @NotEmpty @Size(max = MAX_ORDERS) List<@NotNull @Positive Long> seenOrderIds,
                              @Size(max = MAX_ORDERS) List<@NotNull @Positive Long> orderIds, Boolean merge,
                              @NotNull @Pattern(regexp = REQUEST_ID) String requestId) {}

    public record ClearRequest(@Positive Long shopId, @NotNull @Positive Long tableId,
                               @NotNull @Size(max = MAX_ORDERS) List<@NotNull @Positive Long> seenOrderIds) {}

    /** {@code method} là cash hoặc bank_transfer. {@code tendered} là tiền khách đưa cho cả nhóm, chỉ dùng với tiền mặt. */
    public record CollectRequest(@Positive Long shopId, @NotNull @Positive Long tableId,
                                 @NotEmpty @Size(max = MAX_ORDERS) List<@NotNull @Positive Long> orderIds,
                                 @NotNull @Pattern(regexp = AMOUNT) String amount,
                                 @Pattern(regexp = AMOUNT, message = "Số tiền khách đưa không hợp lệ.") String tendered,
                                 @NotNull @Pattern(regexp = "cash|bank_transfer") String method,
                                 @NotNull @Pattern(regexp = REQUEST_ID) String requestId) {}
}
