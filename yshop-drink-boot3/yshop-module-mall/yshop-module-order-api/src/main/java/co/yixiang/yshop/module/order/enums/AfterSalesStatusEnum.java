/**
 * Copyright (C) 2018-2022
 * All rights reserved, Designed By www.yixiang.co

 */
package co.yixiang.yshop.module.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.stream.Stream;

/**
 * 售后状态枚举
 *
 * @author hupeng
 * @date 2023/6/23
 */
@Getter
@AllArgsConstructor
public enum AfterSalesStatusEnum {

	STATUS_0(0,"Đã gửi yêu cầu, chờ duyệt"),
	STATUS_1(1,"Đã duyệt, chờ khách gửi hàng hoặc chờ hoàn tiền"),
	STATUS_2(2,"Khách đã gửi hàng"),
	STATUS_3(3,"Đã hoàn tất");

	private Integer value;
	private String desc;

	public static AfterSalesStatusEnum toType(int value) {
		return Stream.of(AfterSalesStatusEnum.values())
				.filter(p -> p.value == value)
				.findAny()
				.orElse(null);
	}


}
