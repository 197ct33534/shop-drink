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
 * 支付相关枚举
 */
@Getter
@AllArgsConstructor
public enum PayTypeEnum {

	CASH("cash","Tiền mặt"),
	BANK_TRANSFER("bank_transfer","Chuyển khoản"),
	VIETQR_SIMULATED("vietqr_simulated","VietQR (mô phỏng)"),
	/** Đơn tách tiền đang thu dở, hoặc đã thu đủ bằng nhiều cách. Từng lần thu nằm ở yshop_store_order_payment. */
	MIXED("mixed","Nhiều phương thức"),
	ALI("alipay","Alipay"),
	WEIXIN("weixin","WeChat Pay"),
	YUE("yue","Số dư tài khoản"),
	INTEGRAL("integral","Đổi điểm");


	private String value;
	private String desc;

	public static PayTypeEnum toType(String value) {
		return Stream.of(PayTypeEnum.values())
				.filter(p -> p.value.equals(value))
				.findAny()
				.orElse(null);
	}

	/** Tên hiển thị cho người dùng. Giữ nguyên giá trị lạ để không giấu dữ liệu. */
	public static String describe(String value) {
		PayTypeEnum type = toType(value);
		return type == null ? value : type.desc;
	}


}
