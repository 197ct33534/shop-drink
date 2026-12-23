/**
 * Copyright (C) 2018-2022
 * All rights reserved, Designed By www.yixiang.co

 */
package co.yixiang.yshop.module.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 应用来源相关枚举
 */
@Getter
@AllArgsConstructor
public enum UpdateOrderEnum {

	UPDATE_ORDER("updateOrder","Sửa đơn"),
	ORDER_SEND("orderSend","Đã gửi đơn đi giao"),
	RMARK("remark","Ghi chú"),
	SEND_INFO("sendInfo","Thông tin giao hàng");


	private String value;
	private String desc;


}
