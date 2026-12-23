package co.yixiang.yshop.server.config;

import cn.hutool.crypto.digest.DigestUtil;
import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.web.config.WebProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.util.List;

@Configuration(proxyBeanMethods = false)
public class GuestRequestRateLimitConfiguration implements WebMvcConfigurer {

    private static final int WINDOW_MS = 60_000;
    private static final DefaultRedisScript<Long> ACQUIRE = new DefaultRedisScript<>("""
            local count = tonumber(redis.call('GET', KEYS[1]) or '0')
            if count >= tonumber(ARGV[1]) then
                local remaining = redis.call('PTTL', KEYS[1])
                return remaining >= 0 and remaining or tonumber(ARGV[2])
            end
            if redis.call('INCR', KEYS[1]) == 1 then
                redis.call('PEXPIRE', KEYS[1], ARGV[2])
            end
            return -1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final String prefix;
    private final List<Endpoint> endpoints;

    public GuestRequestRateLimitConfiguration(
            StringRedisTemplate redis, WebProperties web,
            @Value("${YSHOP_GUEST_RATE_RESOLVE_PER_MINUTE:120}") int resolve,
            @Value("${YSHOP_GUEST_RATE_QUOTE_PER_MINUTE:60}") int quote,
            @Value("${YSHOP_GUEST_RATE_CREATE_PER_MINUTE:30}") int create,
            @Value("${YSHOP_GUEST_RATE_RECEIPT_PER_MINUTE:120}") int receipt) {
        this.redis = redis;
        this.prefix = web.getAppApi().getPrefix() + "/store";
        this.endpoints = List.of(
                new Endpoint("resolve", "/table/resolve", "GET", resolve),
                new Endpoint("quote", "/table/quote", "POST", quote),
                new Endpoint("create", "/table/orders", "POST", create),
                new Endpoint("receipt", "/table/orders/receipt", "POST", receipt),
                new Endpoint("vietqr", "/table/orders/vietqr", "POST", create),
                new Endpoint("delivery-quote", "/delivery/quote", "POST", quote),
                new Endpoint("delivery-cart", "/delivery/orders/quote", "POST", quote),
                new Endpoint("delivery-create", "/delivery/orders", "POST", create),
                new Endpoint("delivery-receipt", "/delivery/orders/receipt", "POST", receipt),
                new Endpoint("delivery-vietqr", "/delivery/orders/vietqr", "POST", create));
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        for (var endpoint : endpoints) {
            registry.addInterceptor(new HandlerInterceptor() {
                @Override
                public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                                         Object handler) throws IOException {
                    if (!endpoint.method().equals(request.getMethod())
                            && !("GET".equals(endpoint.method()) && "HEAD".equals(request.getMethod()))) {
                        return true;
                    }
                    return acquire(endpoint, request, response);
                }
            }).addPathPatterns(prefix + endpoint.path());
        }
    }

    private boolean acquire(Endpoint endpoint, HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        // Ignore forwarded-IP headers. Behind a reverse proxy, its connection shares this safety bucket.
        String key = "shop-drink:guest-rate:" + endpoint.scope() + ":" + DigestUtil.sha256Hex(request.getRemoteAddr());
        Long remaining;
        try {
            remaining = redis.execute(ACQUIRE, List.of(key), Integer.toString(endpoint.limit()),
                    Integer.toString(WINDOW_MS));
        } catch (DataAccessException unavailable) {
            remaining = null;
        }
        if (remaining == null) {
            return reject(response, HttpStatus.SERVICE_UNAVAILABLE, 5, "Dịch vụ đang bận. Vui lòng thử lại.");
        }
        if (remaining == -1) {
            return true;
        }
        return reject(response, HttpStatus.TOO_MANY_REQUESTS, Math.max(1, (remaining + 999) / 1000),
                "Bạn thao tác quá nhanh. Vui lòng thử lại sau.");
    }

    private static boolean reject(HttpServletResponse response, HttpStatus status, long retryAfter,
                                  String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
        response.getWriter().write(JsonUtils.toJsonString(CommonResult.error(status.value(), message)));
        return false;
    }

    private record Endpoint(String scope, String path, String method, int limit) {
        Endpoint {
            if (limit <= 0) {
                throw new IllegalArgumentException("Guest rate limit must be positive for " + scope);
            }
        }
    }
}
