/**
 * Copyright (C) 2018-2022
 * All rights reserved, Designed By www.yixiang.co

 */
package co.yixiang.yshop.module.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.stream.Stream;

/**
 * @author hupeng
 * 订单相关枚举
 */
@Getter
@AllArgsConstructor
public enum OrderStatusEnum {

	STATUS__1(-1,"Tất cả đơn"),
	STATUS_0(0,"Chưa thanh toán"),
	STATUS_1(1,"Chờ gửi hàng"),
	STATUS_2(2,"Chờ nhận hàng"),
	STATUS_3(3,"Chờ đánh giá"),
	STATUS_4(4,"Đã hoàn tất"),
	STATUS_MINUS_1(-1,"Đang hoàn tiền"),
	STATUS_MINUS_2(-2,"Đã hoàn tiền"),
	STATUS_MINUS_3(-3,"Hoàn tiền");



	private Integer value;
	private String desc;

	public static OrderStatusEnum toType(int value) {
		return Stream.of(OrderStatusEnum.values())
				.filter(p -> p.value == value)
				.findAny()
				.orElse(null);
	}


}
