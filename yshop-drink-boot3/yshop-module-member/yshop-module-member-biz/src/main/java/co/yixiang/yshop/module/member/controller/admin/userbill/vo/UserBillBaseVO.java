package co.yixiang.yshop.module.member.controller.admin.userbill.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDateTime;


/**
* 用户账单 Base VO，提供给添加、修改、详细的子 VO 使用
* 如果子 VO 存在差异的字段，请不要添加到这里，影响 Swagger 文档生成
*/
@Data
public class UserBillBaseVO {

    @Schema(description = "用户uid", required = true, example = "9419")
    @NotNull(message = "Thiếu mã người dùng")
    private Long uid;

    @Schema(description = "关联id", required = true, example = "18439")
    @NotNull(message = "Thiếu mã liên kết")
    private String linkId;

    @Schema(description = "0 = 支出 1 = 获得", required = true)
    @NotNull(message = "Bạn chưa chọn loại giao dịch (0 = chi, 1 = nhận)")
    private Byte pm;

    @Schema(description = "账单标题", required = true)
    @NotNull(message = "Bạn chưa nhập tiêu đề giao dịch")
    private String title;

    @Schema(description = "明细种类", required = true)
    @NotNull(message = "Bạn chưa chọn nhóm giao dịch")
    private String category;

    @Schema(description = "明细类型", required = true, example = "2")
    @NotNull(message = "Bạn chưa chọn loại giao dịch")
    private String type;

    @Schema(description = "明细数字", required = true)
    @NotNull(message = "Bạn chưa nhập giá trị giao dịch")
    private BigDecimal number;

    @Schema(description = "剩余", required = true)
    @NotNull(message = "Thiếu số dư còn lại")
    private BigDecimal balance;

    @Schema(description = "备注", required = true)
    @NotNull(message = "Bạn chưa nhập ghi chú")
    private String mark;

    @Schema(description = "0 = 带确定 1 = 有效 -1 = 无效", required = true, example = "1")
    @NotNull(message = "Bạn chưa chọn trạng thái (0 = chờ xác nhận, 1 = hợp lệ, -1 = không hợp lệ)")
    private Integer status;

}
