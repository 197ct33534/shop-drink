package co.yixiang.yshop.module.infra.framework.file.core.client.sftp;

import co.yixiang.yshop.module.infra.framework.file.core.client.FileClientConfig;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * Sftp 文件客户端的配置类
 *
 * @author yshop
 */
@Data
public class SftpFileClientConfig implements FileClientConfig {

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

    /**
     * 主机地址
     */
    @NotEmpty(message = "Máy chủ không được để trống")
    private String host;
    /**
     * 主机端口
     */
    @NotNull(message = "Cổng không được để trống")
    private Integer port;
    /**
     * 用户名
     */
    @NotEmpty(message = "Tên người dùng không được để trống")
    private String username;
    /**
     * 密码
     */
    @NotEmpty(message = "Mật khẩu không được để trống")
    private String password;

}
