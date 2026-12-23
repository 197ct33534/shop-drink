<template>
	<uv-navbar
	  :fixed="false"
	  :title="title"
	  left-arrow
	  @leftClick="$onClickLeft"
	/>
	<view class="pay-page container position-relative">
		<view class="pay-page__content">
			<view class="pay-page__section">
				<template v-if="store.distance > 0">
					<list-cell class="pay-page__cell pay-page__cell--location">
						<view class="flex-fill d-flex justify-content-between align-items-center">
							<view class="store-name flex-fill">{{ orderType == 'takeout' ? 'Giao hàng' : 'Nhận tại quán' }}</view>
							<uv-switch activeColor="#09b4f1" v-model="active" @change="takout">
							</uv-switch>
						</view>
					</list-cell>
				</template>

				<template v-if="orderType == 'takeout'">
					<list-cell @click="chooseAddress">
						<view v-if="address.realName" class="w-100 d-flex flex-column">
							<view class="d-flex align-items-center justify-content-between mb-10">
								<view class="font-size-lg text-color-base">
									{{ address.address + ' ' + address.detail }}
								</view>
								<image src="/static/images/navigator-1.png" class="pay-page__arrow"></image>
							</view>
							<view class="d-flex text-color-assist font-size-sm align-items-center">
								<view class="mr-10">{{ address.realName }}</view>
								<view>{{ address.phone }}</view>
							</view>
						</view>
						<view v-else class="flex-fill d-flex justify-content-between align-items-center">
							<view class="store-name flex-fill">Chọn địa chỉ giao hàng</view>
							<image src="/static/images/navigator-1.png" class="pay-page__arrow"></image>
						</view>
					</list-cell>
				</template>
			</view>

			<view class="pay-page__section">
				<template>
					<list-cell class="pay-page__cell pay-page__cell--location" @click="goToShop">
						<view class="flex-fill d-flex justify-content-between align-items-center">
							<view class="store-name flex-fill">{{ store.name }}</view>
							<image src="/static/images/navigator-1.png" class="pay-page__arrow"></image>
						</view>
					</list-cell>
				</template>

				<template>
					<list-cell arrow class="pay-page__cell pay-page__cell--meal-time" v-if="orderType == 'takein'">
						<view class="flex-fill d-flex justify-content-between align-items-center"
							@click="takeinTIme = !takeinTIme">
							<view class="title">Giờ nhận món</view>
							<view class="time">
								{{ takeinRange[defaultSelector[0]].name }}
								<u-picker confirm-text="Chọn" cancel-text="Hủy" v-model="takeinTIme" :range="takeinRange" range-key="name" mode="selector"
									@cancel="takeinCancelTime" @confirm="takeinConfirmTime"
									:default-selector="defaultSelector"></u-picker>
							</view>
						</view>
					</list-cell>
					<list-cell class="pay-page__cell pay-page__cell--contact" last :hover="false" v-if="orderType == 'takein'">
						<view class="flex-fill d-flex justify-content-between align-items-center">
							<view class="title flex-fill">Số điện thoại</view>
							<view class="time"><input class="text-right" placeholder="Nhập số điện thoại" :value="member.mobile" />
							</view>
							<button class="pay-page__contact-tip font-size-sm">Tự điền</button>
						</view>
					</list-cell>
				</template>
				<template v-if="orderType == 'takeout'">
					<list-cell>
						<view class="w-100 d-flex flex-column">
							<view class="d-flex align-items-center font-size-base text-color-base">
								<view class="flex-fill">Dự kiến giao lúc</view>
								<view class="mr-10">
									{{ defaultTime }}
									<u-picker confirm-text="Chọn" cancel-text="Hủy" :default-time="defaultTime" v-model="takeoutTIme" :params="paramsTime"
										mode="time" @cancel="cancelTime" @confirm="choiceTime"></u-picker>
								</view>
							</view>
						</view>
					</list-cell>
				</template>
			</view>
			<!-- 购物车列表 begin -->
			<view class="pay-page__section pay-page__section--cart">
				<view class="pay-page__cart d-flex flex-column">
					<list-cell last v-for="(item, index) in cart" :key="index">
						<view class="w-100 d-flex flex-column">
							<view class="d-flex align-items-center mb-10">
								<view
									class="d-flex flex-fill justify-content-between align-items-center text-color-base font-size-lg">
									<image class="pay-page__cart-thumb" mode="aspectFill" :src="item.image">
									</image>
								</view>
								<view class="pay-page__cart-name overflow-hidden">
									<view class="text-color-base font-size-lg">{{ item.name }}</view>
								</view>
								<view
									class="d-flex flex-fill justify-content-between align-items-center text-color-base font-size-lg">
									<view>x{{ item.number }}</view>
									<view>{{ formatVnd(item.price) }}</view>
								</view>
							</view>
							<view class="text-truncate font-size-base text-color-assist">{{ item.valueStr }}</view>
						</view>
					</list-cell>
				</view>
				<list-cell arrow @click="goToPackages">
					<view class="flex-fill d-flex justify-content-between align-items-center">
						<view class="text-color-base">Voucher</view>
						<view v-if="coupons == 0" class="text-color-base">Chưa có voucher</view>
						<view v-else-if="coupon.title" class="text-color-danger">
							{{ coupon.title }} (giảm {{ formatVnd(coupon.value) }} cho đơn từ {{ formatVnd(coupon.least) }})
						</view>
						<view v-else class="text-color-primary">Có {{ coupons }} voucher</view>
					</view>
				</list-cell>
				<list-cell last>
					<view class="flex-fill d-flex justify-content-end align-items-center">
						<view>
							Tiền món {{ formatVnd(total) }}
							<text v-if="orderType == 'takeout'">, phí giao {{ formatVnd(store.deliveryPrice) }}</text>
							<text v-if="discount">, giảm {{ formatVnd(discount) }}</text>
							, cần trả
						</view>
						<view class="font-size-extra-lg font-weight-bold">{{ formatVnd(amount) }}</view>
					</view>
				</list-cell>
			</view>
			<!-- 购物车列表 end -->
			<view class="pay-page__notice d-flex align-items-center justify-content-start font-size-sm text-color-warning">
			</view>
			<!-- 支付方式 begin -->
			<view class="pay-page__payment">
				<list-cell last :hover="false"><text>Cách thanh toán</text></list-cell>
				<list-cell>
					<view class="pay-page__payment-row pay-page__payment-row--disabled d-flex align-items-center justify-content-between w-100"
						@click="setPayType('yue')">
						<view class="iconfont iconbalance line-height-100 pay-page__payment-icon"></view>
						<view class="flex-fill">Ví (còn {{ formatVnd(member.nowMoney) }})</view>
						<view class="font-size-sm" v-if="member.nowMoney == 0">Số dư không đủ</view>
						<view class="iconfont line-height-100 pay-page__checkbox pay-page__checkbox--checked iconradio-button-on" v-if="payType == 'yue'">
						</view>
						<view class="iconfont line-height-100 pay-page__checkbox iconradio-button-off" v-else></view>
					</view>
				</list-cell>
				<list-cell last>
					<view class="pay-page__payment-row d-flex align-items-center justify-content-between w-100" @click="setPayType('weixin')">
						<view class="iconfont iconwxpay line-height-100 pay-page__payment-icon pay-page__payment-icon--wechat"></view>
						<view class="flex-fill">WeChat Pay</view>
						<view class="iconfont line-height-100 pay-page__checkbox pay-page__checkbox--checked iconradio-button-on" v-if="payType == 'weixin'">
						</view>
						<view class="iconfont line-height-100 pay-page__checkbox iconradio-button-off" v-else></view>
					</view>
				</list-cell>
				<!-- #ifdef H5 -->
				<list-cell>
					<view class="pay-page__payment-row d-flex align-items-center justify-content-between w-100" @click="setPayType('alipay')">
						<view class="iconfont-yshop icon-alipay line-height-100 pay-page__payment-icon pay-page__payment-icon--alipay"></view>
						<view class="flex-fill">Alipay</view>
						<view class="iconfont line-height-100 pay-page__checkbox pay-page__checkbox--checked iconradio-button-on" v-if="payType == 'alipay'" ></view>
						<view class="iconfont line-height-100 pay-page__checkbox iconradio-button-off" v-else ></view>     
					</view>
				</list-cell>
				<!-- #endif -->
			</view>
			<!-- 支付方式 end -->
			<!-- 备注 begin -->
			<list-cell last @click="goToRemark">
				<view class="pay-page__remark d-flex flex-fill align-items-center justify-content-between overflow-hidden">
					<view class="flex-shrink-0 mr-20">Ghi chú</view>
					<view class="text-color-primary flex-fill text-truncate text-right">{{ form.remark || 'Thêm ghi chú' }}
					</view>
				</view>
			</list-cell>
			<!-- 备注 end -->
		</view>
		<!-- 付款栏 begin -->
		<view class="pay-page__footer w-100 position-fixed fixed-bottom d-flex align-items-center justify-content-between bg-white">
			<view class="pay-page__footer-label font-size-sm">Tổng cộng </view>
			<view class="pay-page__footer-amount font-size-lg flex-fill">{{ formatVnd(amount) }}</view>
			<view class="pay-page__footer-btn bg-primary h-100 d-flex align-items-center just-content-center text-color-white font-size-base"
				@tap="debounce(submit, 500)">Thanh toán</view>
		</view>
		<!-- 付款栏 end -->
		<modal :show="ensureAddressModalVisible" custom :mask-closable="false" :radius="'0rpx'" width="90%">
			<view class="pay-page__modal">
				<view class="d-flex justify-content-end">
					<image src="/static/images/pay/close.png" class="pay-page__modal-close"
						@tap="ensureAddressModalVisible = false"></image>
				</view>
				<view class="pay-page__modal-title d-flex just-content-center align-items-center">
					<view class="font-size-extra-lg text-color-base">Kiểm tra lại địa chỉ giao hàng</view>
				</view>
				<view
					class="d-flex font-size-base text-color-base font-weight-bold align-items-center justify-content-between mb-20">
					<view>{{ address.realName }}</view>
					<view>{{ address.phone }}</view>
				</view>
				<view class="d-flex font-size-sm text-color-assist align-items-center justify-content-between mb-40">
					<view class="pay-page__modal-address">{{ address.address + address.detail }}</view>
					<button type="primary" size="mini" plain class="pay-page__modal-change-btn"
						@click="chooseAddress">Sửa địa chỉ</button>
				</view>
				<button type="primary" class="pay-page__modal-submit" @tap="debounce(pay, 500)">Xác nhận và thanh toán</button>
			</view>
		</modal>
		<uv-toast ref="uToast"></uv-toast>
	</view>
</template>

<script setup>
import { formatVnd } from "@/utils/util"
import {
  ref,
  computed,
  nextTick
} from 'vue'
import { useMainStore } from '@/store/store'
import { storeToRefs } from 'pinia'
import { onLoad,onShow ,onPullDownRefresh,onHide} from '@dcloudio/uni-app'
import { formatDateTime,isWeixin } from '@/utils/util'
import  debounce  from '@/uni_modules/uv-ui-tools/libs/function/debounce'

import {
  orderSubmit,
  payUnify,
  getWechatConfig
} from '@/api/order'
import {
  couponCount
} from '@/api/coupon'
// #ifdef H5
import * as jweixin from 'weixin-js-sdk'
// #endif
const main = useMainStore()
const { orderType,address, store,location,isLogin,member,mycoupon } = storeToRefs(main)
const active = ref(false)
const title = ref('Thanh toán')
const jsStr = ref('')
const cart = ref([])
const form = ref({
	remark: ''
})
const  ensureAddressModalVisible = ref(false)
const  takeoutTIme = ref(false) // 外卖取餐时间picker
const paramsTime = ref({
	year: false,
	month: false,
	day: false,
	hour: true,
	minute: true,
	second: false
})
const defaultTime = ref('00:00')
const takeinTIme = ref(false) // 到店自取时间selector
const takeinRange = ref([{
		name: 'Nhận ngay',
		value: 0
	},
	{
		name: 'Sau 10 phút',
		value: 10
	},
	{
		name: 'Sau 20 phút',
		value: 20
	},
	{
		name: 'Sau 30 phút',
		value: 30
	},
	{
		name: 'Sau 40 phút',
		value: 40
	},
	{
		name: 'Sau 50 phút',
		value: 50
	}
])
const defaultSelector = ref([0])
const payType = ref('yue') // Mặc định trả bằng số dư; WeChat/Alipay cần tài khoản Trung Quốc
const coupons = ref(0) // 可用优惠券数量
const coupon = ref(main.mycoupon) // 选中的
const subscribeMss = ref({
	'takein': '',
	'takeout': '',
	'takein_made': '',
	'takeout_made': ''
})// 微信订阅信息
const uToast = ref()

const total = computed(() =>{
	return cart.value.reduce((acc, cur) => acc + cur.number * cur.price, 0);
})
const discount = computed(() => coupon.value.id ? Math.min(total.value, Number(coupon.value.value) || 0) : 0)
const amount = computed(() =>{
	let amount = cart.value.reduce((acc, cur) => acc + cur.number * cur.price, 0);
	// 加配送费
	if (orderType.value == 'takeout') {
		amount += parseFloat(store.value.deliveryPrice) || 0;
	}

	
	// 减去优惠券
	amount -= discount.value;
	if(amount < 0){
		amount = 0
	}
	return amount.toFixed(2);
})

onShow(() => {
	coupon.value = main.mycoupon
	let date = new Date(new Date().getTime() + 3600000); // 一个小时后
	let hour = date.getHours();
	let minute = date.getMinutes();
	if (hour < 10) {
		hour = '0' + hour;
	}
	if (minute < 10) {
		minute = '0' + minute;
	}
	defaultTime.value = hour + ':' + minute;
	
	console.log('member:',member.value)
	
	if(orderType.value == 'takeout'){
		active.value = true
	}else{
		active.value = false
	}
	
	getCoupons();
	
	let paytype = uni.getStorageSync('paytype');
	payType.value = paytype ? paytype : 'yue';
	
})
onHide(() => {
	subscribeMss.value = [];
	coupons.value = 0;
})
onLoad((option) => {
	cart.value = uni.getStorageSync('cart')
	// Tải lại trang làm mất thông tin quán. Quay về thực đơn để chọn lại, giỏ hàng vẫn còn
	if (!store.value.id) {
		uni.switchTab({ url: '/pages/menu/menu' })
		return
	}
	if(option.remark) {
		form.value.remark = option.remark
	}
})

const getSubscribeMss = async() => {
	 let data = []
	if (data) {
		subscribeMss.value = data;
	}
}
// 更改支付方式
const setPayType = (paytype) => {
	payType.value = 'weixin';
	payType.value= paytype;
	uni.setStorage({
		key: 'paytype',
		data: paytype
	})
}
const getCoupons = async() => {
	//0=通用,1=自取,2=外卖
	let type = orderType.value == 'takeout' ? 2 : 1;
	let data = await couponCount({
		shop_id: store.value.id ? store.value.id : 0,
		type: type
	});
	if (data) {
		coupons.value = data;
	}
}
// 选择时间
const choiceTime = (value) => {
	let hour = value.hour;
	let minute = value.minute;

	let date = new Date(new Date().getTime() + 3600000); // 一个小时后
	let nowhour = date.getHours();
	let nowminute = date.getMinutes();

	if ((hour * 60 * 60 + minute * 60) * 1000 - 3600000 < (nowhour * 60 * 60 + nowminute * 60) * 1000) {
		uToast.value.show({
			message: 'Vui lòng chọn giờ giao sau ít nhất 1 tiếng',
			type: 'error'
		});
		return
	}

	if (hour < 10) {
		hour = '0' + hour;
	}
	if (minute < 10) {
		minute = '0' + minute;
	}
	defaultTime.value = hour + ':' + minute;
	takeoutTIme.value = false;
}
const cancelTime = (value) => {
	takeoutTIme.value = false;
}
// 到店自取-取消选择取餐时间
const takeinCancelTime = (value) => {
	takeinTIme.value = false;
}
// 到店自取-选择取餐时间
const takeinConfirmTime = (value) => {
	defaultSelector.value = value;
}
// 是否外卖开关
const takout = (value) => {
	let type = 'takeout';
	if (value == false) {
		type = 'takein';
	}
	main.SET_ORDER_TYPE(type);

	// 如果存在优惠券看看需不需要清除
	if (coupon.value.hasOwnProperty('type')) {
		//0=通用,1=自取,2=外卖
		if (coupon.value.type != 0) {
			if (coupon.value.type == 1 && orderType.value == 'takeout') {
				main.SET_COUPON({});
				coupon.value = {};
			}
			if (coupon.value.type == 2 && orderType.value != 'takeout') {
				main.SET_COUPON({});
				coupon.value = {};
			}
		}
	}
	subscribeMss.value = [];
	coupons.value = 0;
	getCoupons();
}
const goToRemark = () => {
	uni.navigateTo({
		url: '/pages-checkout/remark/remark?remark=' + form.value.remark
	});
}
const chooseAddress = () => {
	uni.navigateTo({
		url: '/pages-user/address/address?is_choose=true&scene=pay'
	});
}
const goToPackages = () => {
	let newamount = total.value;
	let coupon_id = coupon.value.id ? coupon.value.id : 0;
	let type = orderType.value == 'takeout' ? 2 : 1;
	let shop_id = store.value.id;
	uni.navigateTo({
		url: '/pages-checkout/packages/index?amount=' + newamount + '&coupon_id=' + coupon_id +
			'&shopId=' + shop_id + '&orderType=' + type
	});
}
const goToShop = () => {
	uni.navigateTo({
		url: `/pages-checkout/shop/shop`
	});
}
const submit = () => {
	if (orderType.value == 'takeout') {
		// 外卖类型
		if (typeof address.value.id == 'undefined') {
			uToast.value.show({
				message: 'Vui lòng chọn địa chỉ giao hàng',
				type: 'error'
			});
			return
		}

		// 起送价钱
		if (store.value.minPrice > total.value) {
			uToast.value.show({
				message: 'Quán giao đơn từ ' + formatVnd(store.value.minPrice),
				type: 'error'
			});
			return
		}

		pay();

	} else {
		pay();
	}
}
const pay = async() => {
	let that = this;
	// // #ifdef MP-WEIXIN
	// await new Promise(function(revolve) {
	// 	//订阅号信息id
	// 	 let subscribeMss = ['KBtfY9G1IWCzC6q-ZKo-Q-MmdP7aaF79nx0XFcBf3h4'];

	// 	wx.showModal({
	// 		title: '温馨提示',
	// 		content: '为更好的促进您与商家的交流，小程序需要在您成交时向您发送消息',
	// 		confirmText: "同意",
	// 		cancelText: "拒绝",
	// 		success: function(res) {
	// 			if (res.confirm) {
	// 				uni.requestSubscribeMessage({
	// 					tmplIds: subscribeMss,
	// 					complete(res) {
	// 						console.log(res)
	// 						revolve(true)
	// 					}
	// 				});
	// 			} else {
	// 				revolve(true)
	// 			}
	// 		}
	// 	})
	// });
	

	// #endif
	if(amount.value == 0){
		payType.value = 'yue'
	}
	uni.showLoading({
		title: 'Đang tải'
	});

	let data = {
		orderType: orderType.value, // 购买类型:takein=自取,takeout=外卖
		addressId:orderType.value == 'takeout' ? address.value.id : 0, // 外卖配送地址
		shopId: store.value.id, // 店铺id
		mobile: member.value.mobile, // 联系电话
		gettime: takeinRange.value[defaultSelector.value[0]].value, // 取餐时间
		payType: payType.value, // 支付类型
		remark: form.value.remark, // 备注
		productId: [],
		spec: [],
		number: [],
		couponId: coupon.value.id ? coupon.value.id : 0 // 优惠券id
	};

	cart.value.forEach((item, index) => {
		data.productId.push(item.id);
		data.spec.push(item.valueStr.replace(/,/g, '|'));
		//data.spec.push(item.valueStr);
		data.number.push(item.number);
	});

	//console.log(data);
	let order = await orderSubmit(data);
	if (!order) {
		uni.hideLoading();
		return;
	}
	
	main.DEL_COUPON()
    if(amount.value == 0){
		uToast.value.show({
			message: 'Đơn 0 đ được tự động thanh toán bằng ví',
			type: 'success'
		});
		balancePay(order);
		uni.hideLoading()
		return
   }

	if (payType.value == 'weixin') {
		// 微信支付
		weixinPay(order);
	} else if (payType.value == 'yue') {
		// 余额支付
		balancePay(order);
	} else if (payType.value == 'alipay') {
		// 余额支付
		aliPay(order);
	} 
	uni.hideLoading()
	return
}
const balancePay = async(order) => {
	let from = 'routine'
	// #ifdef H5
	from = 'h5'
	// #endif
	let pay = await payUnify({
		uni: order.orderId,
		from: from,
		paytype: 'yue'
	});

	uni.hideLoading();
	if (!pay) {
		return;
	}

	member.value.nowMoney -= amount.value
	main.SET_MEMBER(member.value)
	uni.removeStorageSync('cart');
	uni.switchTab({
		url: '/pages/order/order',
		fail(res) {
			console.log(res);
		}
	});
}
const weixinPay = async(order) => {
	let from = 'routine'
	// #ifdef H5
	from = 'h5'
	if(isWeixin()){
		from = 'wechat'
	}
	
	// #endif
	//let that = this;
	let data = await payUnify({
		uni: order.orderId,
		from: from,
		paytype: 'weixin'
	});
	console.log('param2:',data)
	if (!data) {
		uni.hideLoading();
		return;
	}
	if (data.trade_type == 'MWEB') {
		// #ifdef H5
		// 微信外的H5
		console.log('data:',data)
		location.href = data.data;
		// #endif
		console.log('data1:',data)
	} else if (data.trade_type == 'JSAPI') {
		console.log('param:',data)

		// #ifdef MP-WEIXIN
		uni.requestPayment({
			provider: 'wxpay',
			timeStamp: data.data.timeStamp,
			nonceStr: data.data.nonceStr,
			package: data.data.package,
			signType: 'MD5',
			paySign: data.data.paySign,
			success: function(res) {

				uni.removeStorageSync('cart');
				uni.switchTab({
					url: '/pages/order/order'
				});
			},
			fail: function(err) {
				console.log('fail:' + JSON.stringify(err));
			}
		});
		// #endif
	} else if (data.trade_type == 'W-JSAPI'){
		//公众号支付
	
		
	}else if (data.trade_type == 'APP') {

	}
}
const aliPay = async(order) => {

	// #ifdef H5
	//let that = this;
	if(isWeixin()){
		uni.showToast({
			title: 'Mở bằng trình duyệt để thanh toán qua Alipay',
			icon: 'none'
		})
		return
	}
	let data = await payUnify({
		uni: order.orderId,
		from: 'h5',
		paytype: 'alipay'
	});

	console.log('data:',data.data)
  // 支付宝支付，这里只要提交表单
	let form = data.data
	const div = document.createElement('formdiv');
	div.innerHTML = form;
	document.body.appendChild(div);      
	//document.forms[0].setAttribute('target', ' self');
	document.forms[0].submit();
	//div.remove();

// #endif


}




</script>

<style lang="scss" scoped>
// 支付页局部 token（与 uni.scss 全局变量配合）
$pay-page-padding: $spacing-row-lg;
$pay-page-section-gap: $spacing-row-lg;
$pay-page-content-offset: 130rpx;
$pay-arrow-size: 50rpx;
$pay-arrow-offset-right: -10rpx;
$pay-cart-name-width: 65%;
$pay-payment-icon-size: 44rpx;
$pay-checkbox-size: 36rpx;
$pay-checkbox-gap: 10rpx;
$pay-payment-gap: 10rpx;
$pay-footer-height: 100rpx;
$pay-footer-shadow: 0 0 20rpx rgba($color: #000, $alpha: 0.1);
$pay-footer-z-index: 1;
$pay-footer-label-margin: $spacing-row-base;
$pay-footer-btn-padding-x: 60rpx;
$pay-remark-margin-bottom: 110rpx;
$pay-notice-padding-y: $spacing-row-base;
$pay-wechat-color: #7eb73a;
$pay-alipay-color: #07b4fd;
$pay-modal-close-size: 40rpx;
$pay-modal-title-margin-bottom: 40px;
$pay-modal-address-max-width: 60%;
$pay-contact-tip-border-width: 2rpx;
$pay-contact-tip-padding-y: 6rpx;
$pay-contact-tip-padding-x: 10rpx;
$pay-contact-tip-margin-left: 10rpx;
$pay-modal-btn-radius: 50rem;
$pay-modal-btn-line-height: 3;
$pay-modal-change-btn-line-height: 2;

.pay-page {
	padding: $pay-page-padding;
	--pay-cart-thumb-size: #{$img-size-lg};

	&__content {
		margin-bottom: $pay-page-content-offset;
	}

	&__section {
		margin-bottom: $pay-page-section-gap;

		&--cart {
			margin-bottom: 0;
		}
	}

	&__arrow {
		position: relative;
		width: $pay-arrow-size;
		height: $pay-arrow-size;
		margin-right: $pay-arrow-offset-right;
	}

	&__cell--location {
		.store-name {
			font-size: $font-size-lg;
		}

		.iconfont {
			font-size: $pay-arrow-size;
			line-height: 100%;
			color: $color-primary;
		}
	}

	&__contact-tip {
		margin-left: $pay-contact-tip-margin-left;
		padding: $pay-contact-tip-padding-y $pay-contact-tip-padding-x;
		border: $pay-contact-tip-border-width solid $color-primary;
		color: $color-primary;
	}

	&__cart-name {
		width: $pay-cart-name-width;
	}

	&__cart-thumb {
		flex-shrink: 0;
		width: var(--pay-cart-thumb-size);
		height: var(--pay-cart-thumb-size);
	}

	&__notice {
		padding: $pay-notice-padding-y 0;
	}

	&__payment {
		margin-bottom: $pay-page-section-gap;
	}

	&__payment-row {
		&--disabled {
			color: $text-color-grey;
		}
	}

	&__payment-icon {
		margin-right: $pay-payment-gap;
		font-size: $pay-payment-icon-size;

		&--wechat {
			color: $pay-wechat-color;
		}

		&--alipay {
			color: $pay-alipay-color;
		}
	}

	&__checkbox {
		margin-left: $pay-checkbox-gap;
		font-size: $pay-checkbox-size;

		&--checked {
			color: $color-primary;
		}
	}

	&__remark {
		margin-bottom: $pay-remark-margin-bottom;
	}

	&__footer {
		z-index: $pay-footer-z-index;
		height: $pay-footer-height;
		box-shadow: $pay-footer-shadow;
	}

	&__footer-label {
		margin-left: $pay-footer-label-margin;
	}

	&__footer-btn {
		padding: 0 $pay-footer-btn-padding-x;
	}

	&__modal-close {
		width: $pay-modal-close-size;
		height: $pay-modal-close-size;
	}

	&__modal-title {
		margin-bottom: $pay-modal-title-margin-bottom;
	}

	&__modal-address {
		max-width: $pay-modal-address-max-width;
	}

	&__modal-change-btn {
		line-height: $pay-modal-change-btn-line-height;
		padding: 0 1em;
		white-space: nowrap;
	}

	&__modal-submit {
		width: 100%;
		line-height: $pay-modal-btn-line-height;
		border-radius: $pay-modal-btn-radius !important;
	}
}
</style>
