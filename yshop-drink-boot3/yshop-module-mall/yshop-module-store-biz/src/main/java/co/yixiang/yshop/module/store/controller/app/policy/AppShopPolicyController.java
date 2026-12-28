package co.yixiang.yshop.module.store.controller.app.policy;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.store.service.policy.ShopPolicyService;
import jakarta.annotation.security.PermitAll;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

/** Khách xem chính sách đang áp dụng, hoặc bản đã đồng ý khi đặt đơn. */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/store/policy")
public class AppShopPolicyController {
    private final ShopPolicyService policies;

    @GetMapping
    @PermitAll
    public CommonResult<ShopPolicyService.Policy> policy(@RequestParam @Positive Long id) {
        return success(policies.published(id));
    }
}
