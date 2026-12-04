package co.yixiang.yshop.module.order.controller.admin.storeorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDateTime;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 订单 Excel VO
 *
 * @author yshop
 */
@Data
public class StoreOrderExcelVO {

    @ExcelProperty("ID đơn hàng")
    private Long id;

    @ExcelProperty("Mã đơn hàng")
    private String orderId;

    @ExcelProperty("Mã đơn bổ sung")
    private String extendOrderId;

    @ExcelProperty("ID khách hàng")
    private Long uid;

    @ExcelProperty("Tên khách hàng")
    private String realName;

    @ExcelProperty("Điện thoại khách hàng")
    private String userPhone;

    @ExcelProperty("Địa chỉ chi tiết")
    private String userAddress;

    @ExcelProperty("ID giỏ hàng")
    private String cartId;

    @ExcelProperty("Cước vận chuyển")
    private BigDecimal freightPrice;

    @ExcelProperty("Tổng số món")
    private Integer totalNum;

    @ExcelProperty("Tổng tiền đơn hàng")
    private BigDecimal totalPrice;

    @ExcelProperty("Phí giao hàng")
    private BigDecimal totalPostage;

    @ExcelProperty("Số tiền phải trả")
    private BigDecimal payPrice;

    @ExcelProperty("Phí giao hàng phải trả")
    private BigDecimal payPostage;

    @ExcelProperty("Số tiền khấu trừ")
    private BigDecimal deductionPrice;

    @ExcelProperty("ID phiếu ưu đãi")
    private Integer couponId;

    @ExcelProperty("Giá trị phiếu ưu đãi")
    private BigDecimal couponPrice;

    @ExcelProperty("Trạng thái thanh toán")
    private Integer paid;

    @ExcelProperty("Thời điểm thanh toán")
    private LocalDateTime payTime;

    @ExcelProperty("Phương thức thanh toán")
    private String payType;

    @ExcelProperty("Trạng thái đơn hàng (mã)")
    private Integer status;

    @ExcelProperty("Trạng thái hoàn tiền (0: Chưa hoàn, 1: Đang yêu cầu, 2: Đã hoàn)")
    private Integer refundStatus;

    @ExcelProperty("Ảnh yêu cầu hoàn tiền")
    private String refundReasonWapImg;

    @ExcelProperty("Giải trình của khách hàng")
    private String refundReasonWapExplain;

    @ExcelProperty("Thời điểm hoàn tiền")
    private LocalDateTime refundReasonTime;

    @ExcelProperty("Lý do yêu cầu hoàn tiền")
    private String refundReasonWap;

    @ExcelProperty("Lý do từ chối hoàn tiền")
    private String refundReason;

    @ExcelProperty("Số tiền hoàn")
    private BigDecimal refundPrice;

    @ExcelProperty("Mã hãng vận chuyển")
    private String deliverySn;

    @ExcelProperty("Hãng vận chuyển hoặc người giao hàng")
    private String deliveryName;

    @ExcelProperty("Hình thức giao hàng")
    private String deliveryType;

    @ExcelProperty("Mã vận đơn hoặc số điện thoại")
    private String deliveryId;

    @ExcelProperty("Điểm tích lũy")
    private BigDecimal gainIntegral;

    @ExcelProperty("Điểm đã dùng")
    private BigDecimal useIntegral;

    @ExcelProperty("Điểm thực trả")
    private BigDecimal payIntegral;

    @ExcelProperty("Điểm đã hoàn")
    private BigDecimal backIntegral;

    @ExcelProperty("Ghi chú")
    private String mark;

    @ExcelProperty("Mã định danh duy nhất (MD5)")
    private String unique;

    @ExcelProperty("Ghi chú quản trị")
    private String remark;

    @ExcelProperty("ID đơn vị bán")
    private Integer merId;

    @ExcelProperty("ID sản phẩm mua chung (0: Sản phẩm thường)")
    private Long combinationId;

    @ExcelProperty("ID nhóm mua chung (0: Không mua chung)")
    private Long pinkId;

    @ExcelProperty("Giá vốn")
    private BigDecimal cost;

    @ExcelProperty("ID sản phẩm giảm giá nhanh")
    private Long seckillId;

    @ExcelProperty("ID lượt trả giá")
    private Integer bargainId;

    @ExcelProperty("Mã xác nhận")
    private String verifyCode;

    @ExcelProperty("ID chi nhánh")
    private Integer storeId;

    @ExcelProperty("Cách giao (1: Chuyển phát, 2: Nhận tại chi nhánh)")
    private Integer shippingType;

    @ExcelProperty("Kênh thanh toán (0: WeChat Official Account, 1: WeChat Mini Program)")
    private Integer isChannel;

    @ExcelProperty("Đã xóa trong hệ thống")
    private Integer isSystemDel;

    @ExcelProperty("Ngày tạo")
    private LocalDateTime createTime;

}
