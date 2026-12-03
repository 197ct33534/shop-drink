package co.yixiang.yshop.module.store.controller.admin.storetable;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.module.store.dal.dataobject.storetable.StoreTableDO;
import co.yixiang.yshop.module.store.service.storetable.StoreTableService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static co.yixiang.yshop.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/store/table")
@Validated
@RequiredArgsConstructor
public class StoreTableController {
    private final StoreTableService tableService;

    @GetMapping("/list")
    @PreAuthorize("@ss.hasPermission('store:shop:query')")
    public CommonResult<List<StoreTableDO>> list(@RequestParam("shopId") @Positive Long shopId) {
        return success(tableService.list(shopId));
    }

    @PostMapping("/create")
    @PreAuthorize("@ss.hasPermission('store:shop:update')")
    public CommonResult<StoreTableDO> create(@Valid @RequestBody CreateTable request) {
        return success(tableService.create(request.shopId(), request.label()));
    }

    @PutMapping("/set-enabled")
    @PreAuthorize("@ss.hasPermission('store:shop:update')")
    public CommonResult<StoreTableDO> setEnabled(@Valid @RequestBody SetTableEnabled request) {
        return success(tableService.setEnabled(request.id(), request.enabled()));
    }

    @PutMapping("/rotate")
    @PreAuthorize("@ss.hasPermission('store:shop:update')")
    public CommonResult<StoreTableDO> rotate(@RequestParam("id") @Positive Long id) {
        return success(tableService.rotate(id));
    }

    public record CreateTable(@NotNull @Positive Long shopId, @NotBlank @Size(max = 40) String label) {}
    public record SetTableEnabled(@NotNull @Positive Long id, @NotNull Boolean enabled) {}
}
