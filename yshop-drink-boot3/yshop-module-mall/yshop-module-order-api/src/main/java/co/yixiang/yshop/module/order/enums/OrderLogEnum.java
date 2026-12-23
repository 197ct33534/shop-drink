package co.yixiang.yshop.module.order.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.stream.Stream;

/**
 * @author hupeng
 * 订单操作相关枚举
 */
@Getter
@AllArgsConstructor
public enum OrderLogEnum {

	ORDER_TAKE_DESK("desk","Quét mã gọi món"),
	ORDER_TAKE_OUT("takeout","Giao hàng"),
	ORDER_TAKE_IN("takein","Tự đến lấy"),
	PINK_ORDER_FAIL_1("ORDER_EXIST","Không tạo được đơn vì bạn đã tham gia nhóm mua chung này. Bạn hãy thanh toán đơn trước"),
	PINK_ORDER_FAIL_2("ORDER_EXIST","Bạn đã tham gia nhóm mua chung này nên không thể đặt thêm đơn"),
	REFUND_ORDER_SUCCESS("refund_price_success","Đã hoàn tiền"),
	ORDER_EDIT("order_edit","Đã đổi giá đơn"),
	REMOVE_ORDER("remove_order","Đã xóa đơn"),
	EVAL_ORDER("order_eval","Khách đã đánh giá"),
	REFUND_ORDER_APPLY("apply_refund","Khách yêu cầu hoàn tiền"),
	TAKE_ORDER_DELIVERY("user_take_delivery","Khách đã nhận hàng"),
	PAY_ORDER_FAIL("PAY_DEFICIENCY","Số dư không đủ"),
	PAY_ORDER_SUCCESS("pay_success","Khách đã thanh toán"),
	CREATE_ORDER_SUCCESS("SUCCESS","Đã tạo đơn"),
	CREATE_ORDER("yshop_create_order","Đã tạo đơn"),
	NONE_ORDER("NONE","Đơn hợp lệ"),
	DELIVERY_GOODS("delivery_goods", "Đã gửi đơn đi giao"),
	OFFLINE_PAY("offline_pay", "Thanh toán trực tiếp"),
	EXTEND_ORDER("EXTEND_ORDER","Đã tạo đơn");


	private String value;
	private String desc;



	public static OrderLogEnum toType(String value) {
		return Stream.of(OrderLogEnum.values())
				.filter(p -> p.value.equals(value))
				.findAny()
				.orElse(null);
	}

	public static String getDesc(String value) {
		return toType(value) == null ? null : toType(value).desc;
	}

}
