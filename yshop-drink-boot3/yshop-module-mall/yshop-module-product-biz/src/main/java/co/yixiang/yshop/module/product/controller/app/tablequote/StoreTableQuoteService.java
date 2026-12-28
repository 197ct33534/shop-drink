package co.yixiang.yshop.module.product.controller.app.tablequote;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.module.product.dal.dataobject.storeproduct.StoreProductDO;
import co.yixiang.yshop.module.product.dal.dataobject.storeproductattr.StoreProductAttrDO;
import co.yixiang.yshop.module.product.dal.dataobject.storeproductattrvalue.StoreProductAttrValueDO;
import co.yixiang.yshop.module.product.dal.mysql.storeproduct.StoreProductMapper;
import co.yixiang.yshop.module.product.dal.mysql.storeproductattr.StoreProductAttrMapper;
import co.yixiang.yshop.module.product.dal.mysql.storeproductattrvalue.StoreProductAttrValueMapper;
import co.yixiang.yshop.module.product.enums.product.DefaultOption;
import co.yixiang.yshop.module.store.config.CatalogCurrency;
import co.yixiang.yshop.module.store.service.hours.ShopHours;
import co.yixiang.yshop.module.store.service.storetable.StoreTableService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
@RequiredArgsConstructor
public class StoreTableQuoteService {
    public static final String VOUCHER_CODE_FORMAT = "[A-Z0-9][A-Z0-9_-]{0,31}";
    private static final BigDecimal MAX_VND = new BigDecimal("999999999");
    // Distinct codes let the customer page unlock the cart and name the item that needs attention.
    public static final int ITEM_UNAVAILABLE_CODE = 1009000102;
    public static final int VOUCHER_REJECTED_CODE = 1009000103;
    private static final ErrorCode UNAVAILABLE = new ErrorCode(ITEM_UNAVAILABLE_CODE, "Món hoặc tùy chọn đã chọn không còn bán.");
    private static final ErrorCode ITEM_UNAVAILABLE = new ErrorCode(ITEM_UNAVAILABLE_CODE, "Món {} không còn bán với tùy chọn đã chọn.");
    private static final ErrorCode STOCK_SHORT = new ErrorCode(ITEM_UNAVAILABLE_CODE, "Món {} không đủ số lượng. Hiện còn {}.");
    private static final ErrorCode INVALID_PRICE = new ErrorCode(400, "Giá món không hợp lệ cho báo giá VND");
    private static final ErrorCode AMOUNT_LIMIT = new ErrorCode(400, "Tổng báo giá vượt hạn mức");
    private static final ErrorCode DUPLICATE_LINE = new ErrorCode(400, "Gộp số lượng của cùng một món và tùy chọn");
    private static final ErrorCode VND_REQUIRED = new ErrorCode(400, "Chi nhánh chưa hỗ trợ báo giá VND");
    private static final ErrorCode VOUCHER_UNAVAILABLE = new ErrorCode(VOUCHER_REJECTED_CODE, "Mã giảm giá không áp dụng tại chi nhánh này.");
    private static final ErrorCode VOUCHER_MINIMUM = new ErrorCode(VOUCHER_REJECTED_CODE, "Tiền món chưa đạt mức tối thiểu của mã giảm giá.");
    private static final ErrorCode VOUCHER_FREE_ORDER = new ErrorCode(VOUCHER_REJECTED_CODE, "Mã giảm giá này tạo đơn 0 đồng. Vui lòng chọn món khác hoặc bỏ mã.");

    @Value("${YSHOP_GUEST_TABLE_VOUCHER_CODE:}")
    private String voucherCode;
    @Value("${YSHOP_GUEST_TABLE_VOUCHER_SHOP_ID:0}")
    private long voucherShopId;
    @Value("${YSHOP_GUEST_TABLE_VOUCHER_BASIS_POINTS:0}")
    private int voucherBasisPoints;
    @Value("${YSHOP_GUEST_TABLE_VOUCHER_MINIMUM:0}")
    private long voucherMinimum;
    @Value("${YSHOP_GUEST_TABLE_VOUCHER_CAP:-1}")
    private long voucherCap;

    private final StoreTableService tableService;
    private final CatalogCurrency catalogCurrency;
    private final StoreProductMapper products;
    private final StoreProductAttrValueMapper variants;
    private final StoreProductAttrMapper attributes;

    @PostConstruct
    void validateVoucherConfig() {
        if (!voucherCode.isEmpty() && (!voucherCode.matches(VOUCHER_CODE_FORMAT)
                || voucherShopId <= 0 || voucherShopId > Integer.MAX_VALUE
                || voucherBasisPoints <= 0 || voucherBasisPoints > 10_000
                || voucherMinimum < 0 || voucherMinimum > MAX_VND.longValueExact()
                || voucherCap < -1 || voucherCap > MAX_VND.longValueExact())) {
            throw new IllegalArgumentException("Invalid guest table voucher configuration");
        }
    }

    @Transactional(readOnly = true)
    public Quote quote(String token, List<AppStoreTableQuoteController.ItemRequest> items, String requestedVoucher) {
        var table = tableService.resolve(token);
        var branchQuote = quoteShop(table.shopId(), items);
        var subtotal = new BigDecimal(branchQuote.subtotal());
        var discount = voucherDiscount(table.shopId(), subtotal, requestedVoucher);
        return new Quote(table.tableId(), branchQuote.shopId(), branchQuote.currency(), branchQuote.items(),
                branchQuote.subtotal(), discount.toPlainString(), subtotal.subtract(discount).toPlainString(), null);
    }

    @Transactional(readOnly = true)
    public Quote quoteShop(long shopId, List<AppStoreTableQuoteController.ItemRequest> items) {
        return quoteShop(shopId, items, false);
    }

    /** Như {@link #quoteShop}, nhưng cùng một món và tùy chọn được tách dòng khi ghi chú khác nhau. */
    @Transactional(readOnly = true)
    public Quote quoteCounter(long shopId, List<AppStoreTableQuoteController.ItemRequest> items) {
        return quoteShop(shopId, items, true);
    }

    private Quote quoteShop(long shopId, List<AppStoreTableQuoteController.ItemRequest> items, boolean splitByNote) {
        if (shopId > Integer.MAX_VALUE || !"VND".equals(catalogCurrency.forShop((int) shopId))) {
            throw exception(VND_REQUIRED);
        }

        Set<LineKey> seen = new HashSet<>();
        Map<LineKey, Integer> requested = new HashMap<>();
        List<QuoteLine> lines = new ArrayList<>(items.size());
        BigDecimal total = BigDecimal.ZERO;
        for (var item : items) {
            String sku = item.sku() == null ? "" : item.sku();
            StoreProductDO product = products.selectById(item.productId());
            if (product == null || !Integer.valueOf((int) shopId).equals(product.getShopId())
                    || !Integer.valueOf(1).equals(product.getIsShow())) {
                throw exception(UNAVAILABLE);
            }
            // Các dòng cùng món lấy chung một tồn kho, nên so tồn với tổng số ly đã gộp.
            int quantity = requested.merge(new LineKey(item.productId(), sku, null), item.quantity(), Integer::sum);
            PriceSelection selection = priceFor(product, sku, splitByNote ? quantity : item.quantity());
            if (!seen.add(new LineKey(item.productId(), selection.sku(), splitByNote ? item.note() : null))) {
                throw exception(DUPLICATE_LINE);
            }
            BigDecimal price = selection.price();
            BigDecimal lineTotal = price.multiply(BigDecimal.valueOf(item.quantity()));
            total = total.add(lineTotal);
            if (total.compareTo(MAX_VND) > 0) {
                throw exception(AMOUNT_LIMIT);
            }
            lines.add(new QuoteLine(item.productId(), selection.sku(), item.quantity(), product.getStoreName(),
                    price.toPlainString(), lineTotal.toPlainString(), item.note(),
                    optionLabels(item.productId(), selection.sku())));
        }
        return new Quote(null, shopId, "VND", lines, total.toPlainString(), "0", total.toPlainString(), null);
    }

    private List<String> optionLabels(Long productId, String sku) {
        var values = splitSku(sku);
        if (values.stream().noneMatch(OptionLabels::needsName)) {
            return values;
        }
        return OptionLabels.of(values, attributes.selectList(Wrappers.<StoreProductAttrDO>lambdaQuery()
                .eq(StoreProductAttrDO::getProductId, productId).orderByAsc(StoreProductAttrDO::getId)));
    }

    private static List<String> splitSku(String sku) {
        return sku == null || sku.isEmpty() ? List.of() : List.of(sku.split(",", -1));
    }

    private BigDecimal voucherDiscount(long shopId, BigDecimal subtotal, String requestedVoucher) {
        if (requestedVoucher == null) {
            return BigDecimal.ZERO;
        }
        if (voucherCode.isEmpty() || shopId != voucherShopId || !voucherCode.equals(requestedVoucher)) {
            throw exception(VOUCHER_UNAVAILABLE);
        }
        if (subtotal.compareTo(BigDecimal.valueOf(voucherMinimum)) < 0) {
            throw exception(VOUCHER_MINIMUM);
        }
        var discount = subtotal.multiply(BigDecimal.valueOf(voucherBasisPoints, 4))
                .setScale(0, RoundingMode.HALF_UP).min(subtotal);
        if (voucherCap >= 0) {
            discount = discount.min(BigDecimal.valueOf(voucherCap));
        }
        if (discount.compareTo(subtotal) == 0) {
            throw exception(VOUCHER_FREE_ORDER);
        }
        return discount;
    }

    private PriceSelection priceFor(StoreProductDO product, String sku, int quantity) {
        boolean simple = Integer.valueOf(0).equals(product.getSpecType());
        if (!simple && !Integer.valueOf(1).equals(product.getSpecType())) {
            throw exception(ITEM_UNAVAILABLE, product.getStoreName());
        }
        // Khách gửi SKU rỗng cho món không có tùy chọn, hoặc giá trị giữ chỗ nếu mở trang từ trước khi đổi tên.
        boolean plain = DefaultOption.matches(sku);
        List<StoreProductAttrValueDO> matches = variants.selectList(Wrappers.<StoreProductAttrValueDO>lambdaQuery()
                        .eq(StoreProductAttrValueDO::getProductId, product.getId())
                        .eq(!simple && !plain, StoreProductAttrValueDO::getSku, sku));
        if (simple && matches.isEmpty() && sku.isEmpty()) {
            return new PriceSelection(sku, availableVnd(product, product.getPrice(), product.getStock(), quantity));
        }
        var only = matches.size() == 1 ? matches.get(0) : null;
        boolean placeholder = only != null && DefaultOption.isValue(only.getSku());
        StoreProductAttrValueDO variant;
        if (only != null && (placeholder ? plain : simple && sku.isEmpty())) {
            variant = only;
        } else if (simple && only == null || sku.isEmpty()) {
            variant = null;
        } else {
            variant = matches.stream().filter(match -> sku.equals(match.getSku())).findFirst().orElse(null);
        }
        if (variant == null) {
            throw exception(ITEM_UNAVAILABLE, product.getStoreName());
        }
        // Dòng giá giữ chỗ không phải là tùy chọn: báo giá, đơn và biên nhận không mang tên của nó.
        return new PriceSelection(variant.getSku() == null || variant == only && placeholder ? "" : variant.getSku(),
                availableVnd(product, variant.getPrice(), variant.getStock(), quantity));
    }

    private BigDecimal availableVnd(StoreProductDO product, BigDecimal amount, Integer stock, int quantity) {
        if (stock == null || stock < quantity) {
            throw exception(STOCK_SHORT, product.getStoreName(), stock == null ? 0 : Math.max(0, stock));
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

    private record LineKey(Long productId, String sku, String note) {}

    private record PriceSelection(String sku, BigDecimal price) {}

    /** {@code ordering} chỉ có trong báo giá trả cho khách: quán có đang nhận đơn không. */
    public record Quote(Long tableId, Long shopId, String currency, List<QuoteLine> items,
                        String subtotal, String discount, String total,
                        @JsonInclude(JsonInclude.Include.NON_NULL) ShopHours.Status ordering) {
        Quote withOrdering(ShopHours.Status status) {
            return new Quote(tableId, shopId, currency, items, subtotal, discount, total, status);
        }
    }

    public record QuoteLine(Long productId, String sku, Integer quantity, String name, String unitPrice, String lineTotal,
                            String note, List<String> options) {
        /**
         * Options for staff and guests to read. Orders saved before labels existed fall back to the SKU values.
         * Đơn cũ của món không có tùy chọn còn lưu giá trị giữ chỗ: không in ra.
         */
        public List<String> optionLabels() {
            var labels = options == null ? splitSku(sku) : options;
            return labels.size() == 1 && DefaultOption.isValue(labels.get(0)) ? List.of() : labels;
        }
    }
}
