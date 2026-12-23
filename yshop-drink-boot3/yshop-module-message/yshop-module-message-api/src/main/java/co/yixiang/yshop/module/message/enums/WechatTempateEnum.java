/**
 * Copyright (C) 2018-2022
 * All rights reserved, Designed By www.yixiang.co
 * 注意：
 * 本软件为www.yixiang.co开发研制，未经购买不得使用
 * 购买后可获得全部源代码（禁止转卖、分享、上传到码云、github等开源平台）
 * 一经发现盗用、分享等行为，将追究法律责任，后果自负
 */
package co.yixiang.yshop.module.message.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 微信公众号模板枚举
 */
@Getter
@AllArgsConstructor
public enum WechatTempateEnum {
    PAY_SUCCESS("pay_success","Thông báo thanh toán thành công"),
    DELIVERY_SUCCESS("delivery_success","Thông báo đã gửi hàng"),
    REFUND_SUCCESS("refund_success","Thông báo hoàn tiền thành công"),
    RECHARGE_SUCCESS("recharge_success","Thông báo nạp tiền thành công"),
    TEMPLATES("template","Tin nhắn mẫu từ tài khoản chính thức WeChat"),
    SUBSCRIBE("subscribe","Tin nhắn đăng ký từ Mini Program");

    private String value; //模板编号
    private String desc; //模板id
}
