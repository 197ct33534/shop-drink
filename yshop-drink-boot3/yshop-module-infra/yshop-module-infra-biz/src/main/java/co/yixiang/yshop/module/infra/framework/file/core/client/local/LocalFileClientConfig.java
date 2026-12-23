package co.yixiang.yshop.module.infra.framework.file.core.client.local;

import co.yixiang.yshop.module.infra.framework.file.core.client.FileClientConfig;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.NotEmpty;

/**
 * 本地文件客户端的配置类
 *
 * @author yshop
 */
@Data
public class LocalFileClientConfig implements FileClientConfig {

    /**
     * 基础路径
     */
    @NotEmpty(message = "Đường dẫn cơ sở không được để trống")
    private String basePath;

    /**
     * 自定义域名
     */
    @NotEmpty(message = "Tên miền không được để trống")
    @URL(message = "Tên miền phải ở định dạng URL")
    private String domain;

}
