package co.yixiang.yshop.module.shop.controller.admin.service.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 我的服务 Excel VO
 *
 * @author yshop
 */
@Data
public class ServiceExcelVO {

    @ExcelProperty("id")
    private Long id;

    @ExcelProperty("Tiêu đề")
    private String name;

    @ExcelProperty("Biểu tượng")
    private String image;

    @ExcelProperty("Loại (pages = trang, miniprogram = mở Mini Program, menu = thực đơn, content = nội dung, call = gọi điện)")
    private String type;

    @ExcelProperty("Chi tiết")
    private String content;

    @ExcelProperty("Mã cấp cha")
    private Integer pid;

    @ExcelProperty("app_id của Mini Program")
    private String appId;

    @ExcelProperty("Đường dẫn trang")
    private String pages;

    @ExcelProperty("Số điện thoại")
    private String phone;

    @ExcelProperty("Độ ưu tiên")
    private Integer weigh;

    @ExcelProperty("Trạng thái (0 = ẩn, 1 = hiện)")
    private Integer status;

    @ExcelProperty("Thời gian thêm")
    private LocalDateTime createTime;

}
