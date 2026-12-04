package co.yixiang.yshop.module.product.controller.app.tablequote;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.module.product.dal.dataobject.storeproduct.StoreProductDO;
import co.yixiang.yshop.module.product.dal.dataobject.storeproductattrvalue.StoreProductAttrValueDO;
import co.yixiang.yshop.module.product.dal.mysql.storeproduct.StoreProductMapper;
import co.yixiang.yshop.module.product.dal.mysql.storeproductattrvalue.StoreProductAttrValueMapper;
import co.yixiang.yshop.module.store.config.CatalogCurrency;
import co.yixiang.yshop.module.store.service.storetable.StoreTableService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class StoreTableQuoteService {
    private static final BigDecimal MAX_VND = new BigDecimal("999999999");
    private static final ErrorCode UNAVAILABLE = new ErrorCode(400, "Món hoặc số lượng đã chọn không còn khả dụng");
    private static final ErrorCode INVALID_PRICE = new ErrorCode(400, "Giá món không hợp lệ cho báo giá VND");
    private static final ErrorCode AMOUNT_LIMIT = new ErrorCode(400, "Tổng báo giá vượt hạn mức");
    private static final ErrorCode DUPLICATE_LINE = new ErrorCode(400, "Gộp số lượng của cùng một món và tùy chọn");
    private static final ErrorCode VND_REQUIRED = new ErrorCode(400, "Chi nhánh chưa hỗ trợ báo giá VND");

    private final StoreTableService tableService;
    private final CatalogCurrency catalogCurrency;
    private final StoreProductMapper products;
    private final StoreProductAttrValueMapper variants;

    @Transactional(readOnly = true)
    public Quote quote(String token, List<AppStoreTableQuoteController.ItemRequest> items) {
        var table = tableService.resolve(token);
        var branchQuote = quoteShop(table.shopId(), items);
        return new Quote(table.tableId(), branchQuote.shopId(), branchQuote.currency(),
                branchQuote.items(), branchQuote.total());
    }

    @Transactional(readOnly = true)
    public Quote quoteShop(long shopId, List<AppStoreTableQuoteController.ItemRequest> items) {
        if (shopId > Integer.MAX_VALUE || !"VND".equals(catalogCurrency.forShop((int) shopId))) {
            throw exception(VND_REQUIRED);
        }

        Set<LineKey> seen = new HashSet<>();
        List<QuoteLine> lines = new ArrayList<>(items.size());
        BigDecimal total = BigDecimal.ZERO;
        for (var item : items) {
            String sku = item.sku() == null ? "" : item.sku();
            StoreProductDO product = products.selectById(item.productId());
            if (product == null || !Integer.valueOf((int) shopId).equals(product.getShopId())
                    || !Integer.valueOf(1).equals(product.getIsShow())) {
                throw exception(UNAVAILABLE);
            }
            PriceSelection selection = priceFor(product, sku, item.quantity());
            if (!seen.add(new LineKey(item.productId(), selection.sku()))) {
                throw exception(DUPLICATE_LINE);
            }
            BigDecimal price = selection.price();
            BigDecimal lineTotal = price.multiply(BigDecimal.valueOf(item.quantity()));
            total = total.add(lineTotal);
            if (total.compareTo(MAX_VND) > 0) {
                throw exception(AMOUNT_LIMIT);
            }
            lines.add(new QuoteLine(item.productId(), selection.sku(), item.quantity(), product.getStoreName(),
                    price.toPlainString(), lineTotal.toPlainString()));
        }
        return new Quote(null, shopId, "VND", lines, total.toPlainString());
    }

    private PriceSelection priceFor(StoreProductDO product, String sku, int quantity) {
        boolean simple = Integer.valueOf(0).equals(product.getSpecType());
        if (!simple && (!Integer.valueOf(1).equals(product.getSpecType()) || sku.isEmpty())) {
            throw exception(UNAVAILABLE);
        }
        List<StoreProductAttrValueDO> matches = variants.selectList(Wrappers.<StoreProductAttrValueDO>lambdaQuery()
                        .eq(StoreProductAttrValueDO::getProductId, product.getId())
                        .eq(!simple, StoreProductAttrValueDO::getSku, sku));
        if (simple && matches.isEmpty() && sku.isEmpty()) {
            return new PriceSelection(sku, availableVnd(product.getPrice(), product.getStock(), quantity));
        }
        if (!simple) {
            matches = matches.stream().filter(variant -> sku.equals(variant.getSku())).toList();
        }
        if (matches.size() != 1 || (!sku.isEmpty() && !sku.equals(matches.get(0).getSku()))) {
            throw exception(UNAVAILABLE);
        }
        var variant = matches.get(0);
        return new PriceSelection(variant.getSku() == null ? "" : variant.getSku(),
                availableVnd(variant.getPrice(), variant.getStock(), quantity));
    }

    private BigDecimal availableVnd(BigDecimal amount, Integer stock, int quantity) {
        if (stock == null || stock < quantity) {
            throw exception(UNAVAILABLE);
        }
        if (amount == null || amount.signum() < 0 || amount.compareTo(MAX_VND) > 0) {
            throw exception(INVALID_PRICE);
        }
        try {
            return amount.setScale(0, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException invalidVndAmount) {
            throw exception(INVALID_PRICE);
        }
    }

    private record LineKey(Long productId, String sku) {}

    private record PriceSelection(String sku, BigDecimal price) {}

    public record Quote(Long tableId, Long shopId, String currency, List<QuoteLine> items, String total) {}

    public record QuoteLine(Long productId, String sku, Integer quantity, String name, String unitPrice, String lineTotal) {}
}
