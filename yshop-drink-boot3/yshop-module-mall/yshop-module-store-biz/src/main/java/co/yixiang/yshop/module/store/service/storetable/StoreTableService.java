package co.yixiang.yshop.module.store.service.storetable;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.framework.security.core.service.SecurityFrameworkService;
import co.yixiang.yshop.framework.security.core.util.SecurityFrameworkUtils;
import co.yixiang.yshop.module.store.dal.dataobject.storetable.StoreTableDO;
import co.yixiang.yshop.module.store.dal.mysql.storeshop.StoreShopMapper;
import co.yixiang.yshop.module.store.dal.mysql.storetable.StoreTableMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.FORBIDDEN;
import static co.yixiang.yshop.framework.common.exception.enums.GlobalErrorCodeConstants.NOT_FOUND;
import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class StoreTableService {
    private static final ErrorCode TABLE_UNAVAILABLE = new ErrorCode(404, "Mã QR bàn không còn sử dụng được");
    private static final ErrorCode LABEL_EXISTS = new ErrorCode(400, "Tên bàn đã có tại chi nhánh");
    private static final ErrorCode INVALID_LABEL = new ErrorCode(400, "Tên bàn phải có từ 1 đến 40 ký tự");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[A-Za-z0-9_-]{43}");

    private final StoreTableMapper tableMapper;
    private final StoreShopMapper shopMapper;
    private final SecurityFrameworkService securityService;

    public List<StoreTableDO> list(Long shopId) {
        requireShopAccess(shopId);
        return tableMapper.selectList(Wrappers.<StoreTableDO>lambdaQuery()
                .eq(StoreTableDO::getShopId, shopId).orderByAsc(StoreTableDO::getId));
    }

    public StoreTableDO create(Long shopId, String label) {
        requireShopAccess(shopId);
        String normalizedLabel = label.strip();
        if (normalizedLabel.isEmpty() || normalizedLabel.codePoints().anyMatch(Character::isISOControl)) {
            throw exception(INVALID_LABEL);
        }

        StoreTableDO table = new StoreTableDO();
        table.setShopId(shopId);
        table.setLabel(normalizedLabel);
        table.setEnabled(true);
        table.setToken(newToken());
        try {
            tableMapper.insert(table);
        } catch (DuplicateKeyException duplicate) {
            if (tableMapper.selectCount(Wrappers.<StoreTableDO>lambdaQuery()
                    .eq(StoreTableDO::getShopId, shopId).eq(StoreTableDO::getLabel, normalizedLabel)) > 0) {
                throw exception(LABEL_EXISTS);
            }
            throw duplicate;
        }
        return table;
    }

    @Transactional
    public StoreTableDO setEnabled(Long id, boolean enabled) {
        StoreTableDO table = getLockedTable(id);
        tableMapper.update(null, Wrappers.<StoreTableDO>lambdaUpdate()
                .eq(StoreTableDO::getId, id).set(StoreTableDO::getEnabled, enabled));
        table.setEnabled(enabled);
        return table;
    }

    @Transactional
    public StoreTableDO rotate(Long id) {
        StoreTableDO table = getLockedTable(id);
        String token = newToken();
        tableMapper.update(null, Wrappers.<StoreTableDO>lambdaUpdate()
                .eq(StoreTableDO::getId, id).set(StoreTableDO::getToken, token));
        table.setToken(token);
        return table;
    }

    public ResolvedTable resolve(String token) {
        if (token == null || !TOKEN_PATTERN.matcher(token).matches()) {
            throw exception(TABLE_UNAVAILABLE);
        }

        StoreTableDO table = tableMapper.selectOne(Wrappers.<StoreTableDO>lambdaQuery()
                .eq(StoreTableDO::getToken, token).eq(StoreTableDO::getEnabled, true));
        if (table == null) {
            throw exception(TABLE_UNAVAILABLE);
        }
        var shop = shopMapper.selectById(table.getShopId());
        if (shop == null || !Integer.valueOf(1).equals(shop.getStatus())) {
            throw exception(TABLE_UNAVAILABLE);
        }
        return new ResolvedTable(table.getId(), table.getShopId(), table.getLabel());
    }

    private StoreTableDO getLockedTable(Long id) {
        StoreTableDO table = tableMapper.selectForUpdate(id);
        if (table == null) {
            throw exception(NOT_FOUND);
        }
        requireShopAccess(table.getShopId());
        return table;
    }

    /** Nhân viên chỉ thao tác trên chi nhánh mình. Tài khoản không gắn chi nhánh phải là quản trị cấp cao. */
    public void requireShopAccess(Long shopId) {
        var user = SecurityFrameworkUtils.getLoginUser();
        if (user == null) {
            throw exception(FORBIDDEN);
        }
        Long assignedShop = user.getShopId();
        boolean allowed = assignedShop != null && assignedShop > 0
                ? assignedShop.equals(shopId)
                : securityService.hasRole("super_admin");
        if (!allowed) {
            throw exception(FORBIDDEN);
        }
        if (shopMapper.selectById(shopId) == null) {
            throw exception(NOT_FOUND);
        }
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record ResolvedTable(Long tableId, Long shopId, String label) {}
}
