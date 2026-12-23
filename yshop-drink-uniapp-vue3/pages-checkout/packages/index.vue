<template>
	<uv-navbar
	  :fixed="false"
	  :title="title"
	  left-arrow
	  @leftClick="$onClickLeft"
	/>
	<view class="container packages-page position-relative w-100 h-100 overflow-hidden">
		<uv-empty v-if="coupons.length == 0" mode="coupon" text="Chưa có voucher phù hợp"></uv-empty>

		<scroll-view scroll-y class="packages-list">
			<view class="packages-list__wrapper">
				<view
					class="packages-item"
					v-for="(item, index) in coupons"
					:key="index"
					@tap="openDetailModal(item, index)"
				>
					<view class="packages-ticket">
						<view
							class="packages-ticket__body"
							:class="{ 'packages-ticket__body--selected': item.id == coupon_id }"
						>
							<view class="packages-ticket__left">
								<image
									class="packages-ticket__picture"
									:src="item.image"
									mode="aspectFill"
								></image>
								<view class="packages-ticket__intro">
									<view class="packages-ticket__value">
										<text class="packages-ticket__amount">{{ formatVnd(item.value) }}</text>
										<view>Giảm {{ formatVnd(item.value) }} cho đơn từ {{ formatVnd(item.least) }}</view>
									</view>
									<view class="packages-ticket__type">{{ item.title }}</view>
									<view class="packages-ticket__date u-line-1">
										{{ formatDateTime(item.startTime, 'yyyy-MM-dd') }}-{{ formatDateTime(item.endTime, 'yyyy-MM-dd') }}
									</view>
								</view>
							</view>
							<view class="packages-ticket__right" @click.stop="" v-if="activeTabIndex == 0">
								<view
									v-if="item.id != coupon_id"
									class="packages-ticket__btn packages-ticket__btn--use immediate-use"
									:round="true"
									@tap="useCouponWith(item)"
								>Dùng ngay</view>
								<view
									v-else
									class="packages-ticket__btn packages-ticket__btn--use immediate-use"
									:round="true"
									@tap="cancelCoupon(item)"
								>Bỏ chọn</view>
							</view>
						</view>
					</view>
				</view>
			</view>
		</scroll-view>

		<modal custom :show="detailModalVisible" @cancel="closeDetailModal" width="90%">
			<view class="packages-modal">
				<view class="d-flex font-size-extra-lg text-color-base just-content-center mb-20">{{ coupon.title }}</view>
				<view class="d-flex font-size-sm text-color-base mb-20">Hiệu lực từ {{formatDateTime(coupon.startTime, 'yyyy-MM-dd')}} đến {{formatDateTime(coupon.endTime, 'yyyy-MM-dd')}}</view>
				<view class="d-flex font-size-sm text-color-base mb-20">Nhận lúc {{ formatDateTime(coupon.createTime) }}</view>
				<view class="d-flex font-size-sm text-color-base mb-20">Giảm {{ formatVnd(coupon.value) }} cho đơn từ {{ formatVnd(coupon.least) }}</view>
				<view class="d-flex font-size-sm text-color-base mb-20">Áp dụng cho {{ typeInfo(coupon.type) }}</view>
				<view class="d-flex font-size-sm text-color-base mb-20">Quán áp dụng {{ coupon.shopName }}</view>
				<view class="d-flex align-items-center just-content-center" v-if="activeTabIndex == 0">
					<button type="primary" @tap="useCoupon" class="packages-modal__btn">Dùng ngay</button>
				</view>
			</view>
		</modal>

		<!--轻提示-->
		<uv-toast ref="uToast"></uv-toast>
	</view>
</template>

<script setup>
import { formatVnd } from "@/utils/util"
import {
  ref,
  watch,
  toRaw
} from 'vue'
import { useMainStore } from '@/store/store'
import { storeToRefs } from 'pinia'
import { onLoad,onShow ,onPullDownRefresh,onHide} from '@dcloudio/uni-app'
import { formatDateTime } from '@/utils/util'
import {
  couponMine
} from '@/api/coupon'
const main = useMainStore()
const { isLogin } = storeToRefs(main)
const title = ref('Voucher')
const activeTabIndex = ref(0)
const detailModalVisible = ref(false)
const coupon = ref({})
const couponIndex = ref(0)
const coupons = ref([])
const amount = ref(0)
const buttonLock = ref(false)
const coupon_id = ref(0)
const shop_id = ref(0)
const type = ref(0)
const uToast = ref()

onLoad((options) => {
	if (options.amount) {
		amount.value = options.amount;
	}
	if (options.coupon_id) {
		coupon_id.value = options.coupon_id
	}
	if (options.shopId) {
		shop_id.value = options.shopId;
	}
	if (options.orderType) {
		type.value = options.orderType;
	}
	activeTabIndex.value = 0;
	getCoupons();
})

onPullDownRefresh(() => {
	getCoupons();
})

// 使用范围
const typeInfo = (type) => {
	if (type == 0) {
		return 'Mọi loại đơn';
	}
	if (type == 1) {
		return 'Nhận tại quán';
	}
	if (type == 2) {
		return 'Giao hàng';
	}
}
const getCoupons = async() => {
	let data = await couponMine({shopId: shop_id.value, type: 0, page:1, pagesize:10000});
	uni.stopPullDownRefresh();
	if (data) {
		coupons.value = data.filter(item => item.type == 0 || item.type == type.value);
	}
}
const openDetailModal = (mycoupon, index) => {
	couponIndex.value = index;
	coupon.value = mycoupon;
	detailModalVisible.value = true;
}
// 使用优惠券
const useCouponWith = (mycoupon) => {
	coupon.value = mycoupon;
	useCoupon();
}
// 取消优惠券
const cancelCoupon = () => {
	coupon.value = {}
	coupon_id.value = 0
	main.SET_COUPON({})
}
const closeDetailModal = () => {
	detailModalVisible.value = false;
	coupon.value = {};
}
// 使用优惠及

const useCoupon = () => {
	if (buttonLock.value == true) {
		return;
	}
	buttonLock.value = true
	//console.log('coupon:',coupon.value);
	if (parseFloat(coupon.value.least) > parseFloat(amount.value)) {
		//console.log('pages3:');
		uToast.value.show({
			message: 'Chỉ áp dụng cho đơn từ ' + formatVnd(coupon.value.least),
			type: 'error'
		});
		buttonLock.value = false
	} else {
	    main.SET_COUPON(coupon.value)
		console.log('main.myconpon:',main.mycoupon)
		//prePage().coupon = coupon.value;
		//prePage().coupons = 1; // 哨兵
		
		uni.navigateBack({
			
		})
		
	}
	
}



</script>

<style lang="scss" scoped>
// 选券页局部 token（与 uni.scss 全局变量配合）
$packages-list-offset-nav: 120rpx;
$packages-list-margin-top: $spacing-row-lg;
$packages-list-padding-x: $spacing-row-base;
$packages-item-gap: $spacing-row-lg;
$packages-item-radius: $border-radius-base;
$packages-notch-size: 30rpx;
$packages-notch-offset: 65rpx;
$packages-ticket-radius: 20rpx;
$packages-ticket-divider: $border-color-light;
$packages-ticket-left-width: 70%;
$packages-ticket-right-width: 30%;
$packages-ticket-padding: $spacing-row-base;
$packages-ticket-right-padding-y: 40rpx;
$packages-picture-size: 190rpx;
$packages-amount-font-size: 60rpx;
$packages-date-font-size: 20rpx;
$packages-intro-gap: 10rpx;
$packages-btn-radius: 40rpx;
$packages-btn-padding-x: 20rpx;
$packages-btn-line-height: 40rpx;
$packages-btn-margin-left: 20rpx;
$packages-selected-border-width: 1rpx;
$packages-modal-btn-width: 95%;

/* #ifdef H5 */
page {
	height: 100%;
}
/* #endif */

.packages-page {
	--packages-picture-size: #{$packages-picture-size};
	--packages-list-offset-nav: #{$packages-list-offset-nav};

	display: flex;
	flex-direction: column;
}

.packages-list {
	margin-top: $packages-list-margin-top;
	height: calc(100vh - var(--packages-list-offset-nav));

	/* #ifdef H5 */
	height: calc(100vh - var(--packages-list-offset-nav) - 44px);
	/* #endif */

	&__wrapper {
		display: flex;
		flex-direction: column;
		padding: 0 $packages-list-padding-x;
	}
}

.packages-item {
	display: flex;
	flex-direction: column;
	position: relative;
	margin-bottom: $packages-item-gap;
	background-color: $text-color-white;
	border-radius: $packages-item-radius;
	box-shadow: $box-shadow;

	&::before,
	&::after {
		content: '';
		position: absolute;
		bottom: $packages-notch-offset;
		width: $packages-notch-size;
		height: $packages-notch-size;
		background-color: $bg-color;
		border-radius: $border-radius-circle;
	}

	&::before {
		left: calc(-1 * #{$packages-notch-size} / 2);
	}

	&::after {
		right: calc(-1 * #{$packages-notch-size} / 2);
	}
}

.packages-ticket {
	background-color: $text-color-white;

	&__body {
		display: flex;

		&--selected {
			border: $packages-selected-border-width solid $color-error;
			border-radius: $packages-ticket-radius;
		}
	}

	&__left {
		display: flex;
		width: $packages-ticket-left-width;
		padding: $packages-ticket-padding;
		background-color: $text-color-white;
		border-radius: $packages-ticket-radius;
		border-right: dashed 2rpx $packages-ticket-divider;
	}

	&__picture {
		flex-shrink: 0;
		width: var(--packages-picture-size);
		height: var(--packages-picture-size);
		border-radius: $packages-ticket-radius;
	}

	&__intro {
		margin-left: $packages-intro-gap;
		min-width: 0;
	}

	&__value {
		font-size: $font-size-base;
		color: $uv-warning;

		.packages-ticket__amount {
			margin-right: $packages-intro-gap;
			font-size: $packages-amount-font-size;
			font-weight: bold;
		}
	}

	&__type {
		font-size: $font-size-base;
		color: $uv-info-dark;
	}

	&__date {
		margin-top: $packages-intro-gap;
		font-size: $packages-date-font-size;
		color: $uv-info-dark;
	}

	&__right {
		display: flex;
		align-items: center;
		width: $packages-ticket-right-width;
		padding: $packages-ticket-right-padding-y $packages-ticket-padding;
		background-color: $text-color-white;
		border-radius: $packages-ticket-radius;
	}

	&__btn {
		height: auto;
		margin-left: $packages-btn-margin-left;
		padding: 0 $packages-btn-padding-x;
		font-size: $font-size-sm;
		line-height: $packages-btn-line-height;
		border-radius: $packages-btn-radius;
		color: $text-color-white !important;

		&--use {
			background-color: $uv-warning !important;
		}
	}
}

.packages-modal__btn {
	width: $packages-modal-btn-width;
	border-radius: 50rem !important;
}
</style>
