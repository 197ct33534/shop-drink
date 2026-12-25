package co.yixiang.yshop.server.config;

import co.yixiang.yshop.framework.common.pojo.CommonResult;
import co.yixiang.yshop.framework.common.util.json.JsonUtils;
import co.yixiang.yshop.framework.web.config.WebProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;

/** Closes the public endpoints of the member app (SMS login, WeChat, legacy payment callback) while it is not on sale. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "yshop.member-app.enable", havingValue = "false")
public class MemberAppGate implements WebMvcConfigurer {

    private final WebProperties web;

    public MemberAppGate(WebProperties web) {
        this.web = web;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        String app = web.getAppApi().getPrefix();
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response,
                                     Object handler) throws IOException {
                response.setStatus(HttpStatus.NOT_FOUND.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write(JsonUtils.toJsonString(
                        CommonResult.error(HttpStatus.NOT_FOUND.value(), "Chức năng này chưa được bật")));
                return false;
            }
        }).addPathPatterns(app + "/member/**", app + "/order/notify/**", app + "/express/**",
                web.getAdminApi().getPrefix() + "/mp/open/**");
    }
}
