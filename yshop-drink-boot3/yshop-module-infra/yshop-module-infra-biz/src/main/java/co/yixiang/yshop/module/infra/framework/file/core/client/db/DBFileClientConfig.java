package co.yixiang.yshop.module.infra.framework.file.core.client.db;

import co.yixiang.yshop.module.infra.framework.file.core.client.FileClientConfig;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

/**
 * 基于 DB 存储的文件客户端的配置类
 *
 * @author yshop
 */
@Data
public class DBFileClientConfig implements FileClientConfig {

    /**
     * Tên miền riêng. Để trống khi Admin và trang khách dùng chung tên miền với API
     */
    @URL(message = "Tên miền phải ở định dạng URL")
    private String domain;

}
