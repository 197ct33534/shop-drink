package co.yixiang.yshop.module.order.controller.admin.storeorder;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.order.service.storeorder.OwnerDashboardService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/order/store-order")
public class OwnerDashboardController {
    private final OwnerDashboardService dashboard;

    @GetMapping("/dashboard")
    @PreAuthorize("@ss.hasPermission('order:store-order:query') and @ss.hasPermission('order:store-order:guest-cash')")
    public CommonResult<OwnerDashboardService.Dashboard> summary(@RequestParam @Positive Long shopId) {
        return success(dashboard.summary(shopId));
    }
}
