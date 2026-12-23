<template>
	<uv-navbar
	  :fixed="false"
	  :title="title"
	  left-arrow
	  @leftClick="$onClickLeft"
	/>
	<view class="refund-page">
		<uv-list>
			<uv-list-item title="Tổng tiền hàng"  :rightText="formatVnd(totalPrice)"></uv-list-item>
			<uv-list-item title="Số tiền hoàn"  :rightText="formatVnd(payPrice)"></uv-list-item>
			<uv-list-item title="Hình thức hoàn tiền"  rightText="Toàn bộ đơn"></uv-list-item>
			<uv-list-item title="Lý do hoàn tiền"  rightText="Đã thống nhất với quán"></uv-list-item>
			<uv-list-item title="Ghi chú hoàn tiền" >
				<template #footer><uv-input placeholder="Nhập ghi chú" border="none" v-model="refundReasonWapExplain"></uv-input></template>
			</uv-list-item>
		</uv-list>
		<view class="refund-page__submit">
			<uv-button shape="circle" type="warning" :plain="true" size="small" text="Yêu cầu hoàn tiền" @click="refund()"></uv-button>
		</view>
		<uv-toast ref="toast"></uv-toast>
	</view>
</template>

<script setup>
import { formatVnd } from "@/utils/util"
import {
  ref
} from 'vue'
import { onLoad} from '@dcloudio/uni-app'
import {
  orderRefund
} from '@/api/order'
const title = ref('Yêu cầu hoàn tiền')
const orderId = ref('')
const payPrice = ref('')
const totalPrice = ref('')
const refundReasonWapExplain = ref('')
const toast = ref()
onLoad((option) => {
	console.log('option:',option)
	orderId.value = option.orderId
	payPrice.value = option.payPrice
	totalPrice.value = option.totalPrice
})

const refund  = async() => {
	let data = await orderRefund({refundReasonWapExplain:refundReasonWapExplain.value,uni:orderId.value,text:'Đã thống nhất với quán'});
	if (data) {
		uni.showToast({
			title: 'Đã gửi yêu cầu',
			icon: 'success'
		})
	}
}

</script>

<style lang="scss" scoped>
$refund-padding: $spacing-row-base;
$refund-submit-gap: $spacing-row-base;

.refund-page {
	padding: $refund-padding;

	&__submit {
		margin-top: $refund-submit-gap;
	}
}
</style>
