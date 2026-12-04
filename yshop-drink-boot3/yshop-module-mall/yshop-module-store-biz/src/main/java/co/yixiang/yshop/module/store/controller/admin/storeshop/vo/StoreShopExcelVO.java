package co.yixiang.yshop.module.store.controller.admin.storeshop.vo;

import co.yixiang.yshop.framework.excel.core.convert.JsonConvert;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 门店管理 Excel VO
 *
 * @author yshop
 */
@Data
public class StoreShopExcelVO {

    @ExcelProperty("ID chi nhánh")
    private Long id;

    @ExcelProperty("Tên chi nhánh")
    private String name;

    @ExcelProperty("Điện thoại chi nhánh")
    private String mobile;

    @ExcelProperty("Ảnh đại diện")
    private String image;

    @ExcelProperty(value = "Ảnh chi nhánh", converter = JsonConvert.class)
    private List<String> images;

    @ExcelProperty("Địa chỉ chi tiết")
    private String address;

    @ExcelProperty("Địa chỉ trên bản đồ")
    private String addressMap;

    @ExcelProperty("Kinh độ")
    private String lng;

    @ExcelProperty("Vĩ độ")
    private String lat;

    @ExcelProperty("Bán kính giao hàng (km, 0: Không giao)")
    private Integer distance;

    @ExcelProperty("Giá trị đơn tối thiểu")
    private BigDecimal minPrice;

    @ExcelProperty("Phí giao hàng")
    private BigDecimal deliveryPrice;

    @ExcelProperty("Thông báo")
    private String notice;

    @ExcelProperty("Hoạt động (0: Không, 1: Có)")
    private Integer status;

    @ExcelProperty(value = "ID người quản lý", converter = JsonConvert.class)
    private List<String> adminId;

    @ExcelProperty("ID máy in")
    private String uniprintId;

    @ExcelProperty("Ngày tạo")
    private LocalDateTime createTime;

    @ExcelProperty("Giờ mở cửa")
    private Date startTime;

    @ExcelProperty("Giờ đóng cửa")
    private Date endTime;

}
