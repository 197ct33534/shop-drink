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
 * 后台订单相关枚举
 */
@Getter
@AllArgsConstructor
public enum AdminOrderStatusEnum {

	STATUS_0(0,"Chưa thanh toán"),
	STATUS_1(1,"Chưa giao cho tài xế"),
	STATUS_2(2,"Chờ nhận hàng"),
	STATUS_3(3,"Chờ đánh giá"),
	STATUS_4(4,"Giao dịch hoàn tất"),
	STATUS_5(5,"Đã hoàn tiền"),
	STATUS_6(6,"Đã xóa");




	private Integer value;
	private String desc;

	public static AdminOrderStatusEnum toType(int value) {
		return Stream.of(AdminOrderStatusEnum.values())
				.filter(p -> p.value == value)
				.findAny()
				.orElse(null);
	}


}
