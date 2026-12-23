package co.yixiang.yshop.module.infra.framework.codegen.config;

import co.yixiang.yshop.module.infra.enums.codegen.CodegenFrontTypeEnum;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Collection;

@ConfigurationProperties(prefix = "yshop.codegen")
@Validated
@Data
public class CodegenProperties {

    /**
     * 生成的 Java 代码的基础包
     */
    @NotNull(message = "Gói Java cơ sở không được để trống")
    private String basePackage;

    /**
     * 数据库名数组
     */
    @NotEmpty(message = "Cơ sở dữ liệu không được để trống")
    private Collection<String> dbSchemas;

    /**
     * 代码生成的前端类型（默认）
     *
     * 枚举 {@link CodegenFrontTypeEnum#getType()}
     */
    @NotNull(message = "Loại giao diện cần sinh mã không được để trống")
    private Integer frontType;

}
