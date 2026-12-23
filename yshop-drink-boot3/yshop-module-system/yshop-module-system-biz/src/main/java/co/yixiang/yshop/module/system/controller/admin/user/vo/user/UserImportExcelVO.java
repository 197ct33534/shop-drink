package co.yixiang.yshop.module.system.controller.admin.user.vo.user;

import co.yixiang.yshop.framework.excel.core.annotations.DictFormat;
import co.yixiang.yshop.framework.excel.core.convert.DictConvert;
import co.yixiang.yshop.module.system.enums.DictTypeConstants;
import com.alibaba.excel.annotation.ExcelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

/**
 * 用户 Excel 导入 VO
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Accessors(chain = false) // 设置 chain = false，避免用户导入有问题
public class UserImportExcelVO {

    @ExcelProperty("Tên đăng nhập")
    private String username;

    @ExcelProperty("Tên người dùng")
    private String nickname;

    @ExcelProperty("Mã bộ phận")
    private Long deptId;

    @ExcelProperty("Email người dùng")
    private String email;

    @ExcelProperty("Số điện thoại")
    private String mobile;

    @ExcelProperty(value = "Giới tính", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.USER_SEX)
    private Integer sex;

    @ExcelProperty(value = "Trạng thái tài khoản", converter = DictConvert.class)
    @DictFormat(DictTypeConstants.COMMON_STATUS)
    private Integer status;

}
