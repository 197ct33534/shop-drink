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
public enum AppFromEnum {

	WEIXIN_H5("weixinh5","weixinh5"),
	H5("h5","H5"),
	WECHAT("wechat","Tài khoản chính thức WeChat"),
	APP("app","APP"),
	PC("pc","PC"),
	ROUNTINE("routine","Mini Program"),
	UNIAPPH5("uniappH5","uniappH5");


	private String value;
	private String desc;


}
