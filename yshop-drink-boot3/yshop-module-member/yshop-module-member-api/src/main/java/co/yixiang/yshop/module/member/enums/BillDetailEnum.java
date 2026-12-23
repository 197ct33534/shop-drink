/**
 * Copyright (C) 2018-2022
 * All rights reserved, Designed By www.yixiang.co

 */
package co.yixiang.yshop.module.member.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @author hupeng
 * 账单明细相关枚举
 */
@Getter
@AllArgsConstructor
public enum BillDetailEnum {

	TYPE_1("recharge","Nạp tiền"),
	TYPE_2("brokerage","Hoa hồng"),
	TYPE_3("pay_product","Chi tiêu"),
	TYPE_4("extract","Rút tiền"),
	TYPE_5("pay_product_refund","Hoàn tiền"),
	TYPE_6("system_add","Hệ thống cộng"),
	TYPE_7("system_sub","Hệ thống trừ"),
	TYPE_8("deduction","Trừ"),
	TYPE_9("gain","Thưởng"),
	TYPE_10("sign","Điểm danh"),


	CATEGORY_1("now_money","Số tiền"),
	CATEGORY_2("integral","Điểm");



	private String value;
	private String desc;


}
