package co.yixiang.yshop.module.message.controller.admin.wechattemplate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 微信模板 Excel VO
 *
 * @author yshop
 */
@Data
public class WechatTemplateExcelVO {

    @ExcelProperty("ID mẫu")
    private Integer id;

    @ExcelProperty("Mã mẫu")
    private String tempkey;

    @ExcelProperty("Tên mẫu")
    private String name;

    @ExcelProperty("Nội dung phản hồi")
    private String content;

    @ExcelProperty("ID mẫu")
    private String tempid;

    @ExcelProperty("Thời gian thêm")
    private LocalDateTime createTime;

    @ExcelProperty("Trạng thái")
    private Byte status;

    @ExcelProperty("Loại (template = tin nhắn mẫu, subscribe = tin nhắn đăng ký)")
    private String type;

}
