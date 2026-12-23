package co.yixiang.yshop.framework.swagger.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import jakarta.validation.constraints.NotEmpty;

/**
 * Swagger 配置属性
 *
 * @author yshop
 */
@ConfigurationProperties("yshop.swagger")
@Data
public class SwaggerProperties {

    /**
     * 标题
     */
    @NotEmpty(message = "Tiêu đề không được để trống")
    private String title;
    /**
     * 描述
     */
    @NotEmpty(message = "Mô tả không được để trống")
    private String description;
    /**
     * 作者
     */
    @NotEmpty(message = "Tác giả không được để trống")
    private String author;
    /**
     * 版本
     */
    @NotEmpty(message = "Phiên bản không được để trống")
    private String version;
    /**
     * url
     */
    @NotEmpty(message = "Gói cần quét không được để trống")
    private String url;
    /**
     * email
     */
    @NotEmpty(message = "Email không được để trống")
    private String email;

    /**
     * license
     */
    @NotEmpty(message = "Giấy phép không được để trống")
    private String license;

    /**
     * license-url
     */
    @NotEmpty(message = "URL giấy phép không được để trống")
    private String licenseUrl;

}
