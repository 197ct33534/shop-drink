package co.yixiang.yshop.module.infra.controller.admin.file.vo.file;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Schema(description = "管理后台 - 文件创建 Request VO")
@Data
public class FileCreateReqVO {

    @NotNull(message = "ID cấu hình tệp không được để trống")
    @Schema(description = "文件配置编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "11")
    private Long configId;

    @NotNull(message = "Đường dẫn tệp không được để trống")
    @Schema(description = "文件路径", requiredMode = Schema.RequiredMode.REQUIRED, example = "yshop.jpg")
    private String path;

    @NotNull(message = "Tên tệp gốc không được để trống")
    @Schema(description = "原文件名", requiredMode = Schema.RequiredMode.REQUIRED, example = "yshop.jpg")
    private String name;

    @NotNull(message = "URL tệp không được để trống")
    @Schema(description = "文件 URL", requiredMode = Schema.RequiredMode.REQUIRED, example = "https://www.yixiang.co/yshop.jpg")
    private String url;

    @Schema(description = "文件 MIME 类型", example = "application/octet-stream")
    private String type;

    @Schema(description = "文件大小", example = "2048", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer size;

}
