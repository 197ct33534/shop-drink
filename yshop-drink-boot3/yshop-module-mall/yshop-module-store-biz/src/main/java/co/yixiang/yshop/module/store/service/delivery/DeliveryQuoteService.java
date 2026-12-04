package co.yixiang.yshop.module.store.service.delivery;

import co.yixiang.yshop.framework.common.exception.ErrorCode;
import co.yixiang.yshop.module.store.config.CatalogCurrency;
import co.yixiang.yshop.module.store.dal.mysql.storeshop.StoreShopMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

import static co.yixiang.yshop.framework.common.exception.util.ServiceExceptionUtil.exception;

@Service
public class DeliveryQuoteService {
    private static final BigDecimal MAX_VND = BigDecimal.valueOf(999_999_999L);
    private static final ErrorCode DISABLED = new ErrorCode(403, "Báo giá giao hàng chưa được bật.");
    private static final ErrorCode BRANCH_UNAVAILABLE = new ErrorCode(404, "Chi nhánh chưa nhận giao hàng.");
    private static final ErrorCode DESTINATION_UNKNOWN = new ErrorCode(404, "Không tìm thấy điểm giao thử.");
    private static final ErrorCode OUTSIDE_ZONE = new ErrorCode(409, "Điểm giao nằm ngoài vùng phục vụ.");
    private static final ErrorCode ROUTE_UNAVAILABLE = new ErrorCode(503, "Chưa tính được tuyến giao hàng. Vui lòng thử lại.");

    private final StoreShopMapper shops;
    private final CatalogCurrency currencies;
    private final boolean simulated;

    public DeliveryQuoteService(StoreShopMapper shops, CatalogCurrency currencies,
                                @Value("${YSHOP_DELIVERY_MAP_MODE:off}") String mode) {
        this.shops = shops;
        this.currencies = currencies;
        this.simulated = "simulated".equals(mode);
    }

    public Quote quote(Integer shopId, String destinationId) {
        requireSimulated();

        var shop = shops.selectById(shopId);
        if (shop == null || !Integer.valueOf(1).equals(shop.getStatus())
                || !"VND".equals(currencies.forShop(shopId))
                || shop.getDistance() == null || shop.getDistance() <= 0) {
            throw exception(BRANCH_UNAVAILABLE);
        }

        // Directions' distance.value is expressed in meters. The branch's configured
        // range is interpreted as the maximum route length, inclusive, in kilometers.
        long maxDistanceMeters = shop.getDistance().longValue() * 1000;
        FixtureRoute route = fixtureRoute(shopId, shop.getLat(), shop.getLng(), destinationId);
        if (route.distanceMeters() > maxDistanceMeters) {
            throw exception(OUTSIDE_ZONE);
        }
        return new Quote(shopId, destinationId, route.distanceMeters(), maxDistanceMeters,
                wholeVnd(shop.getDeliveryPrice()), wholeVnd(shop.getMinPrice()), "VND", true, route.address());
    }

    public void requireSimulated() {
        if (!simulated) {
            throw exception(DISABLED);
        }
    }

    private static FixtureRoute fixtureRoute(Integer shopId, String latitude, String longitude,
                                             String destinationId) {
        // These deterministic Goong-shaped distances belong only to the seed's pilot branch
        // at its configured origin. No outbound requests, no geocoding, no straight-line fallback.
        if (shopId != 91001 || !coordinateMatches(latitude, "10.776890")
                || !coordinateMatches(longitude, "106.700980")) {
            throw exception(ROUTE_UNAVAILABLE);
        }

        return switch (destinationId) {
            case "vn-pilot-in-range" -> new FixtureRoute(1500, "Điểm giao mô phỏng trong vùng, Quận 1, TP. Hồ Chí Minh");
            case "vn-pilot-boundary" -> new FixtureRoute(3000, "Điểm giao mô phỏng tại ranh giới, TP. Hồ Chí Minh");
            case "vn-pilot-outside" -> new FixtureRoute(3001, "Điểm giao mô phỏng ngoài vùng, TP. Hồ Chí Minh");
            case "vn-pilot-unavailable" -> throw exception(ROUTE_UNAVAILABLE);
            default -> throw exception(DESTINATION_UNKNOWN);
        };
    }

    private static boolean coordinateMatches(String actual, String expected) {
        if (actual == null) {
            return false;
        }
        try {
            return new BigDecimal(actual).compareTo(new BigDecimal(expected)) == 0;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static String wholeVnd(BigDecimal amount) {
        if (amount == null || amount.signum() < 0 || amount.compareTo(MAX_VND) > 0
                || amount.stripTrailingZeros().scale() > 0) {
            throw exception(BRANCH_UNAVAILABLE);
        }
        return amount.toBigIntegerExact().toString();
    }

    private record FixtureRoute(long distanceMeters, String address) {}

    public record Quote(Integer shopId, String destinationId, long distanceMeters, long maxDistanceMeters,
                        String deliveryFee, String minimumOrderAmount, String currency, boolean simulated,
                        String address) {}
}
