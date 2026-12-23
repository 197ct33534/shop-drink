package co.yixiang.yshop.module.pay.controller.admin.merchantdetails.vo;

import lombok.*;

import com.alibaba.excel.annotation.ExcelProperty;

/**
 * 支付服务商配置 Excel VO
 *
 * @author yshop
 */
@Data
public class MerchantDetailsExcelVO {

    @ExcelProperty("ID bản ghi")
    private String detailsId;

    @ExcelProperty("Kênh thanh toán (aliPay = Alipay, wxPay = WeChat Pay)")
    private String payType;

    @ExcelProperty("ID ứng dụng")
    private String appid;

    @ExcelProperty("Mã đơn vị chấp nhận thanh toán hoặc mã đối tác")
    private String mchId;

    @ExcelProperty("Nguồn chứng chỉ (bắt buộc nếu dùng chứng chỉ cho khóa riêng hoặc khóa công khai, chọn PATH, STR, INPUT_STREAM, CLASS_PATH hoặc URL)")
    private String certStoreType;

    @ExcelProperty("Khóa riêng hoặc chứng chỉ khóa riêng")
    private String keyPrivate;

    @ExcelProperty("Khóa công khai hoặc chứng chỉ khóa công khai")
    private String keyPublic;

    @ExcelProperty("Chứng chỉ bổ sung (SSL, chứng chỉ gốc UnionPay)")
    private String keyCert;

    @ExcelProperty("Mật khẩu chứng chỉ khóa riêng hoặc chứng chỉ key")
    private String keyCertPwd;

    @ExcelProperty("URL nhận thông báo bất đồng bộ")
    private String notifyUrl;

    @ExcelProperty("URL chuyển hướng sau khi thanh toán thành công")
    private String returnUrl;

    @ExcelProperty("Phương thức ký (MD5, RSA, ...)")
    private String signType;

    @ExcelProperty("Tài khoản nhận tiền (hiện dùng cho Alipay)")
    private String seller;

    @ExcelProperty("ID ứng dụng con")
    private String subAppId;

    @ExcelProperty("ID đơn vị chấp nhận thanh toán con")
    private String subMchId;

    @ExcelProperty("Bảng mã (thường là UTF-8)")
    private String inputCharset;

    @ExcelProperty("Môi trường thử nghiệm (0 = không, 1 = có)")
    private Integer isTest;

}
