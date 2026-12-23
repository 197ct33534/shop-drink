package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.framework.common.pojo.PageParam;
import co.yixiang.yshop.framework.common.pojo.PageResult;
import co.yixiang.yshop.framework.excel.core.util.ExcelUtils;
import co.yixiang.yshop.module.order.controller.admin.storeorder.vo.GuestDeliveryOrderExcelVO;
import co.yixiang.yshop.module.order.controller.admin.storeorder.vo.GuestDeskOrderExcelVO;
import co.yixiang.yshop.module.order.convert.storeorder.GuestOrderExcelConvert;
import co.yixiang.yshop.module.order.enums.PayTypeEnum;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskOrderQuery;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskLabelQueue;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskPreparation;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskCash;
import co.yixiang.yshop.module.order.service.storeorder.GuestDeskCancellation;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.time.LocalDateTime;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order")
public class GuestDeskOrderController {
    private final GuestDeskOrderQuery query;
    private final GuestDeskLabelQueue labelQueue;
    private final GuestDeskPreparation preparation;
    private final GuestDeskCash cash;
    private final GuestDeskCancellation cancellation;

    @GetMapping("/guest-shops")
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<List<GuestDeskOrderQuery.ShopChoice>> shops() {
        return success(query.shops());
    }

    @GetMapping("/guest-tables")
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<List<GuestDeskOrderQuery.TableChoice>> tables(
            @RequestParam(required = false) @Positive Long shopId) {
        return success(query.tables(shopId));
    }

    @GetMapping("/guest-unpaid")
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<PageResult<GuestDeskOrderQuery.UnpaidGuestOrder>> unpaid(@Valid GuestOrderPage request) {
        return success(query.unpaid(request.getShopId(), request.getTableId(), request));
    }

    @GetMapping("/guest-queue")
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<PageResult<GuestDeskOrderQuery.QueuedGuestOrder>> queue(@Valid GuestOrderPage request) {
        return success(query.queue(request.getShopId(), request.getTableId(), request));
    }

    @GetMapping("/guest-label-queue")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-prepare')")
    public CommonResult<PageResult<GuestDeskLabelQueue.LabelJob>> labelQueue(@Valid GuestOrderPage request) {
        return success(labelQueue.pending(request.getShopId(), request));
    }

    @PutMapping("/guest-label-state")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-prepare')")
    public CommonResult<GuestDeskLabelQueue.LabelState> labelState(@RequestBody @Valid LabelAction request) {
        return success(labelQueue.change(request.id(), request.shopId(), request.attempt(), request.action(), request.reason()));
    }

    public record LabelAction(@NotNull @Positive Long id, @Positive Long shopId, @NotNull @PositiveOrZero Integer attempt,
                              @NotNull GuestDeskLabelQueue.Action action, @Size(max = 200) String reason) {}

    @GetMapping("/guest-history")
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<PageResult<GuestDeskOrderQuery.UnpaidGuestOrder>> history(@Valid GuestOrderPage request) {
        return success(query.history(request.getShopId(), request.getTableId(), request));
    }

    @GetMapping("/guest-delivery-history")
    @PreAuthorize("@ss.hasPermission('order:store-order:query')")
    public CommonResult<PageResult<GuestDeskOrderQuery.DeliveryOrder>> deliveryHistory(
            @RequestParam(required = false) @Positive Long shopId, @Valid PageParam page) {
        return success(query.deliveryHistory(shopId, page));
    }

    @GetMapping("/guest-history/export-excel")
    @PreAuthorize("@ss.hasPermission('order:store-order:export')")
    public void exportHistory(@RequestParam(required = false) @Positive Long shopId,
                              @RequestParam(required = false) @Positive Long tableId,
                              HttpServletResponse response) throws IOException {
        var rows = query.exportHistory(shopId, tableId).stream().map(GuestOrderExcelConvert::desk).toList();
        ExcelUtils.write(response, "don-qr-tai-ban.xlsx", "Đơn tại bàn", GuestDeskOrderExcelVO.class, rows);
    }

    @GetMapping("/guest-delivery-history/export-excel")
    @PreAuthorize("@ss.hasPermission('order:store-order:export')")
    public void exportDeliveryHistory(@RequestParam(required = false) @Positive Long shopId,
                                      HttpServletResponse response) throws IOException {
        var rows = query.exportDeliveryHistory(shopId).stream().map(GuestOrderExcelConvert::delivery).toList();
        ExcelUtils.write(response, "don-qr-giao-hang.xlsx", "Đơn giao hàng", GuestDeliveryOrderExcelVO.class, rows);
    }

    @PutMapping("/guest-prepare")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-prepare')")
    public CommonResult<GuestDeskPreparation.Result> prepare(@RequestBody @Valid PrepareOrder request) {
        return success(preparation.advance(request.id(), request.shopId(), request.preparationStatus()));
    }

    @PutMapping("/guest-delivery-prepare")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-prepare')")
    public CommonResult<GuestDeskPreparation.Result> prepareDelivery(@RequestBody @Valid PrepareOrder request) {
        return success(preparation.advanceDelivery(request.id(), request.shopId(), request.preparationStatus()));
    }

    public record PrepareOrder(@NotNull @Positive Long id, @Positive Long shopId,
                               @NotNull GuestDeskPreparation.State preparationStatus) {}

    @PutMapping("/guest-cash")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestDeskCash.Capture> captureCash(@RequestBody @Valid CaptureCash request) {
        return success(cash.capture(request.id(), request.shopId(), request.amount(), PayTypeEnum.CASH));
    }

    @PutMapping("/guest-delivery-cash")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestDeskCash.Capture> captureDeliveryCash(@RequestBody @Valid CaptureCash request) {
        return success(cash.captureDelivery(request.id(), request.shopId(), request.amount(), PayTypeEnum.CASH));
    }

    // Thu ngân đã thấy tiền vào tài khoản của quán. Dùng chung quyền thu tiền với tiền mặt.
    @PutMapping("/guest-transfer")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestDeskCash.Capture> captureTransfer(@RequestBody @Valid CaptureCash request) {
        return success(cash.capture(request.id(), request.shopId(), request.amount(), PayTypeEnum.BANK_TRANSFER));
    }

    @PutMapping("/guest-delivery-transfer")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestDeskCash.Capture> captureDeliveryTransfer(@RequestBody @Valid CaptureCash request) {
        return success(cash.captureDelivery(request.id(), request.shopId(), request.amount(), PayTypeEnum.BANK_TRANSFER));
    }

    @GetMapping("/guest-cash-shift")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<GuestDeskCash.Shift> reconcileCash(
            @RequestParam(required = false) @Positive Long shopId,
            @RequestParam @DateTimeFormat(pattern = "uuuu-MM-dd'T'HH:mm:ss") LocalDateTime from,
            @RequestParam @DateTimeFormat(pattern = "uuuu-MM-dd'T'HH:mm:ss") LocalDateTime to) {
        return success(cash.reconcile(shopId, from, to));
    }

    public record CaptureCash(@NotNull @Positive Long id, @Positive Long shopId,
                              @NotNull @Pattern(regexp = "0|[1-9][0-9]{0,8}") String amount) {}

    @PutMapping("/guest-cancel")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cancel')")
    public CommonResult<GuestDeskCancellation.Result> cancel(@RequestBody @Valid CancelOrder request) {
        return success(cancellation.cancel(request.id(), request.shopId(), request.reason(),
                request.expectedPaymentStatus(), request.expectedPreparationStatus()));
    }

    @PutMapping("/guest-delivery-cancel")
    @PreAuthorize("@ss.hasPermission('order:store-order:guest-cancel')")
    public CommonResult<GuestDeskCancellation.Result> cancelDelivery(@RequestBody @Valid CancelOrder request) {
        return success(cancellation.cancelDelivery(request.id(), request.shopId(), request.reason(),
                request.expectedPaymentStatus(), request.expectedPreparationStatus()));
    }

    public record CancelOrder(@NotNull @Positive Long id, @Positive Long shopId,
                              @NotBlank @Size(max = 255) String reason,
                              @NotNull @Pattern(regexp = "PAID|UNPAID") String expectedPaymentStatus,
                              @NotNull @Pattern(regexp = "PENDING|PREPARING|READY|COMPLETED") String expectedPreparationStatus) {}

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class GuestOrderPage extends PageParam {
        @Positive
        private Long shopId;
        @Positive
        private Long tableId;
    }
}
