package co.yixiang.yshop.module.store.controller.app.storetable;

import co.yixiang.yshop.framework.apilog.core.annotation.ApiAccessLog;
import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.store.service.storetable.StoreTableService;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/store/table")
@RequiredArgsConstructor
public class AppStoreTableController {
    private final StoreTableService tableService;

    @GetMapping("/resolve")
    @PermitAll
    @ApiAccessLog(requestEnable = false)
    public CommonResult<StoreTableService.ResolvedTable> resolve(
            @RequestParam(value = "token", required = false) String token, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(tableService.resolve(token));
    }
}
