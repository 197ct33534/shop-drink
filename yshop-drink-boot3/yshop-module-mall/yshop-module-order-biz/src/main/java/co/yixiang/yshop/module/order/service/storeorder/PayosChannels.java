package co.yixiang.yshop.module.order.service.storeorder;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Kênh thanh toán payOS của từng chi nhánh, đọc từ biến môi trường. Cấu hình sai thì máy chủ không khởi động. */
@Component
public class PayosChannels {
    public static final String PAYOS = "payos";
    public static final String SIMULATED = "simulated";
    private static final Pattern SHOP = Pattern.compile("[1-9][0-9]{0,9}");
    private static final Pattern SECRET = Pattern.compile("[A-Za-z0-9_-]{16,128}");
    private static final Set<String> LOOPBACK = Set.of("127.0.0.1", "localhost", "[::1]");

    private final String mode;
    private final List<Channel> channels;
    private final URI api;
    private final String returnUrl;

    public PayosChannels(@Value("${YSHOP_GUEST_VIETQR_MODE:off}") String mode,
                         @Value("${YSHOP_PAYOS_CHANNELS:}") String configured,
                         @Value("${YSHOP_PAYOS_API_URL:https://api-merchant.payos.vn}") String api,
                         @Value("${YSHOP_PAYOS_RETURN_URL:}") String returnUrl) {
        this.mode = mode;
        boolean enabled = PAYOS.equals(mode);
        this.channels = enabled ? parse(configured) : List.of();
        this.api = enabled ? url("YSHOP_PAYOS_API_URL", api) : null;
        this.returnUrl = enabled ? url("YSHOP_PAYOS_RETURN_URL", returnUrl).toString() : null;
    }

    public boolean enabled() {
        return !channels.isEmpty();
    }

    /** {@code payos}, {@code simulated}, hoặc null khi khách của chi nhánh này không trả được bằng mã QR riêng cho đơn. */
    public String mode(long shopId) {
        return enabled() ? of(shopId) == null ? null : PAYOS : SIMULATED.equals(mode) ? SIMULATED : null;
    }

    /** Cách nhận VietQR của cả máy chủ: payos, simulated hoặc off. */
    public String mode() {
        return enabled() ? PAYOS : SIMULATED.equals(mode) ? SIMULATED : "off";
    }

    Channel of(long shopId) {
        return channels.stream().filter(channel -> channel.shops().contains(shopId)).findFirst().orElse(null);
    }

    List<Channel> all() {
        return channels;
    }

    URI api() {
        return api;
    }

    String returnUrl() {
        return returnUrl;
    }

    /** Không in giá trị đã nhập trong lỗi, vì có khóa bí mật. */
    static List<Channel> parse(String configured) {
        var channels = new ArrayList<Channel>();
        var used = new HashSet<Long>();
        for (String entry : configured.strip().split(";")) {
            if (entry.isBlank()) {
                continue;
            }
            String[] parts = entry.strip().split("\\|", -1);
            boolean valid = parts.length == 4;
            for (int i = 1; valid && i < 4; i++) {
                valid = SECRET.matcher(parts[i].strip()).matches();
            }
            var shops = new ArrayList<Long>();
            for (String shop : parts[0].split(",", -1)) {
                valid = valid && SHOP.matcher(shop.strip()).matches() && used.add(Long.valueOf(shop.strip()));
                if (valid) {
                    shops.add(Long.valueOf(shop.strip()));
                }
            }
            if (!valid) {
                throw new IllegalArgumentException("YSHOP_PAYOS_CHANNELS không hợp lệ ở kênh thứ " + (channels.size() + 1)
                        + ". Mỗi kênh ghi: mã chi nhánh|Client ID|API Key|Checksum Key. Nhiều chi nhánh chung kênh cách nhau"
                        + " bằng dấu phẩy, nhiều kênh cách nhau bằng dấu chấm phẩy, mỗi chi nhánh chỉ thuộc một kênh.");
            }
            channels.add(new Channel(List.copyOf(shops), parts[1].strip(), parts[2].strip(), parts[3].strip()));
        }
        if (channels.isEmpty()) {
            throw new IllegalArgumentException("YSHOP_GUEST_VIETQR_MODE=payos cần khai báo YSHOP_PAYOS_CHANNELS.");
        }
        return List.copyOf(channels);
    }

    private static URI url(String variable, String value) {
        URI url;
        try {
            url = URI.create(value.strip());
        } catch (IllegalArgumentException malformed) {
            url = null;
        }
        boolean secure = url != null && url.getHost() != null && ("https".equals(url.getScheme())
                || "http".equals(url.getScheme()) && LOOPBACK.contains(url.getHost()));
        if (!secure || url.getUserInfo() != null || url.getFragment() != null) {
            throw new IllegalArgumentException(variable + " phải là địa chỉ https đầy đủ.");
        }
        return url;
    }

    /** {@code shops} theo thứ tự khai báo. Khoản không tra ra đơn được đưa cho chi nhánh đầu tiên kiểm tra. */
    record Channel(List<Long> shops, String clientId, String apiKey, String checksumKey) {
        @Override
        public String toString() {
            return "Channel" + shops;
        }
    }
}
