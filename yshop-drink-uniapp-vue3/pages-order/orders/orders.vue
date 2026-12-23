<template>
	<uv-navbar
	  :fixed="false"
	  :title="title"
	  left-arrow
	  @leftClick="$onClickLeft"
	/>
	<view class="container orders-page">
		<view class="bg-white">
			<uv-tabs :list="tabList" :current="current" @change="change" keyName="name" :scrollable="false"></uv-tabs>
		</view>
		<view class="orders-page__list d-flex flex-column w-100">
			<view class="orders-item" v-for="item in orders" :key="item.orderId" @tap="detail(item.orderId)">
				<list-cell :hover="false">
					<view class="w-100 d-flex align-items-center">
						<view class="flex-fill d-flex flex-column">
							<view class="font-size-lg text-color-base orders-item__shop">
								{{ item.shop.name }}
							</view>
							<view class="font-size-sm text-color-assist">Số nhận món: {{ item.numberId }}</view>
							<view class="font-size-sm text-color-assist">Mã đơn: {{ item.orderId }}</view>
						</view>
						<view class="font-size-lg text-color-primary">
							{{ item.statusDto.title }}
						</view>
					</view>
				</list-cell>
				<list-cell :hover="false" last>
					<view class="w-100 d-flex flex-column">
						<view class="w-100 text-truncate font-size-lg text-color-base orders-item__goods">
							<view class="flex orders-item__goods-row mb-2" v-for="(good, gIndex) in item.cartInfo" :key="good.id || `${good.title}-${gIndex}`">
								<image :src="good.image" mode="aspectFill" class="orders-item__thumb" lazy-load></image>
								<view class="flex flex-column">
									<view class="font-size-medium mt-1 text-color-base">{{ good.title }}</view>
									<view class="font-size-sm mt-1">{{ good.spec }}</view>
									<view class="font-size-sm mt-2">×{{ good.number }}  {{ formatVnd(good.price) }}</view>
								</view>
							</view>
						</view>
						<view class="d-flex justify-content-between align-items-center orders-item__meta">
							<view class="font-size-sm text-color-assist">
								{{formatDateTime(item.createTime) }}
							</view>
							<view class="d-flex font-size-sm text-color-base align-items-center">
								<view class="orders-item__summary">{{ goodsNum(item.cartInfo) }} món · {{ item.paid > 0 ? 'Đã trả' : 'Chưa thanh toán' }}</view>
								<view class="font-size-lg">{{ formatVnd(item.payPrice) }}</view>
							</view>
						</view>
						<view class="d-flex align-items-center justify-content-end orders-item__actions">
							<button
								v-if="item.paid > 0 && item.status == 1 && item.refundStatus == 0"
								class="orders-item__btn"
								plain
								size="mini"
								@tap.stop="receive(item)"
							>Đã nhận món</button>
							<button class="orders-item__btn" plain size="mini" @tap="detail(item.orderId)">Chi tiết đơn hàng</button>
						</view>
					</view>
				</list-cell>
			</view>
		</view>
		<uv-empty v-if="orders.length == 0" mode="order"></uv-empty>
	</view>
</template>


<script setup>
import { formatVnd } from "@/utils/util"
import {
  ref,
  computed
} from 'vue'
import { useMainStore } from '@/store/store'
import { storeToRefs } from 'pinia'
import { onLoad,onPullDownRefresh,onReachBottom} from '@dcloudio/uni-app'
import { formatDateTime,kmUnit } from '@/utils/util'
import {
  orderGetOrders,
  orderReceive
} from '@/api/order'
const main = useMainStore()
const { isLogin } = storeToRefs(main)
const title = ref('Đơn của bạn')

const page = ref(1)
const pageSize = ref(10)
const orders = ref([])
const tabList = ref([{
			type: -1,
			name: 'Tất cả',
		}, {
			type: 0,
			name: 'Chờ thanh toán',
		}, {
			type: 1,
			name: 'Đang xử lý'
		}, {
			type: 4,
			name: 'Hoàn tất'
		}, {
			type: -3,
			name: 'Hoàn tiền'
		}]
)
const current = ref(0)
const type = ref(-1)

const goodsNum = computed(() => { //计算单个饮品添加到购物车的数量
	return (goods) => {
		let num = 0;
		goods.forEach(good => num += parseInt(good.number))
		return num;
	}
})
onLoad(() => {
	if(!isLogin.value) {
		uni.navigateTo({url: '/pages-user/login/login'})
	}
	getOrders(false)
})
onPullDownRefresh(() => {
	 getOrders(true)
})
onReachBottom(() => {
	getOrders(false)
})

// tab栏切换
const change = (e) => {
	type.value = e.type
	getOrders(true)
}

let requestId = 0
let loading = false
const getOrders = async(isRefresh = false) => {
	if(loading && !isRefresh) return
	const id = ++requestId
	loading = true
	uni.showLoading({
		title: 'Đang tải'
	})
	if(isRefresh) {
		orders.value = []
		page.value = 1
	}
	try {
		let ordersData = await orderGetOrders({page:page.value, limit:pageSize.value,type:type.value});
		if(id !== requestId) return
		if(ordersData) {
			orders.value = orders.value.concat(ordersData)
			page.value += 1
		}
	} catch (error) {
		if(id === requestId) uni.showToast({title: 'Không tải được đơn hàng', icon: 'none'})
	} finally {
		if(id === requestId) {
			loading = false
			uni.stopPullDownRefresh();
			uni.hideLoading()
		}
	}
}
const detail = (id) => {
	uni.navigateTo({
		url: '/pages-order/orders/detail?id=' + id
	})
}
// 确认收到货
const receive  = async(order) => {
	let data = await orderReceive({uni:order.orderId});
	if (data) {
		await getOrders(true)
	}
}
	

</script>

<style lang="scss" scoped>
$orders-list-padding-x: $spacing-row-base;
$orders-list-padding-bottom: 0;
$orders-item-gap: $spacing-row-lg;
$orders-section-gap: $spacing-row-base;
$orders-btn-gap: $spacing-row-base;
$orders-summary-gap: $spacing-row-base;
$orders-thumb-size: 160rpx;
$orders-thumb-radius: 8rpx;

.orders-page {
	--orders-thumb-size: #{$orders-thumb-size};

	&__list {
		padding: $orders-list-padding-x;
		padding-bottom: $orders-list-padding-bottom;
	}
}

.orders-item {
	margin-bottom: $orders-item-gap;

	&__shop {
		margin-bottom: $orders-section-gap;
	}

	&__goods {
		margin-bottom: $orders-section-gap;
	}

	&__thumb {
		flex-shrink: 0;
		width: var(--orders-thumb-size);
		height: var(--orders-thumb-size);
		margin-right: $spacing-row-lg;
		border-radius: $orders-thumb-radius;
	}

	&__meta {
		margin-bottom: $orders-item-gap;
	}

	&__summary {
		margin-right: $orders-summary-gap;
	}

	&__btn + &__btn {
		margin-left: $orders-btn-gap;
	}
}
</style>
