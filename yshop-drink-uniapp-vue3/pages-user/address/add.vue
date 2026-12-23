<template>
	<uv-navbar
	  :fixed="false"
	  :title="title"
	  left-arrow
	  @leftClick="$onClickLeft"
	/>
	<view class="container address-form">
		<list-cell :hover="false">
			<view class="address-form__field">
				<view class="address-form__label">Người nhận</view>
				<input class="address-form__input" placeholder="Nhập tên người nhận" v-model="form.realName" placeholder-class="text-color-assist" />
			</view>
		</list-cell>
		<list-cell :hover="false">
			<view class="address-form__field">
				<view class="address-form__label">Điện thoại</view>
				<input class="address-form__input" placeholder="Nhập số điện thoại người nhận" v-model="form.phone" placeholder-class="text-color-assist" />
			</view>
		</list-cell>
		<list-cell :hover="false">
			<view class="address-form__field">
				<view class="address-form__label">Địa chỉ giao hàng</view>
				<view class="address-form__input" @click="chooseLocation">{{ form.address ? form.address : 'Vui lòng chọn địa chỉ giao hàng' }}</view>
			</view>
		</list-cell>
		<list-cell :hover="false">
			<view class="address-form__field">
				<view class="address-form__label">Địa chỉ chi tiết</view>
				<input class="address-form__input" placeholder="Nhập số nhà, tầng, căn hộ" v-model="form.detail" placeholder-class="text-color-assist" />
			</view>
		</list-cell>
		<list-cell :hover="false">
			<view class="address-form__field">
				<view class="address-form__label">Địa chỉ mặc định</view>
				<view class="address-form__radio-group">
					<view class="address-form__radio" :class="{ 'address-form__radio--checked': !form.isDefault }" @tap="form.isDefault = 0">Không</view>
					<view class="address-form__radio" :class="{ 'address-form__radio--checked': form.isDefault }" @tap="form.isDefault = 1">Có</view>
				</view>
			</view>
		</list-cell>
		<view class="address-form__actions">
			<button type="primary" size="default" class="rounded-pill address-form__btn" @tap="save">Lưu</button>
		</view>
	</view>
</template>

<script setup>
import {
  ref,
  computed
} from 'vue'
import { useMainStore } from '@/store/store'
import { storeToRefs } from 'pinia'
import { onLoad,onShow } from '@dcloudio/uni-app'
import { formatDateTime,prePage } from '@/utils/util'
import {
  getAddressAddAndEdit
} from '@/api/address'
const main = useMainStore()
const { isLogin,addresses } = storeToRefs(main)
const title = ref('Chỉnh sửa địa chỉ')

const form = ref({
	realName: '',
	isDefault: 0,
	phone: '',
	address: '',
	detail: '',
	latitude: '',
	longitude: ''
})

onLoad((option) => {
	//为了方便演示，这里用本地缓存
	console.log('option:',option)
	if (option.id) {
		form.value = addresses.value.find(item => item.id == option.id)
	}
})

const save = async() => {
	form.value.phone = String(form.value.phone || '').replace(/[\s.]/g, '').replace(/^\+?84/, '0')
	if (!/^0[35789]\d{8}$/.test(form.value.phone)) {
		uni.showToast({ title: 'Số điện thoại không hợp lệ', icon: 'none' })
		return
	}
	let data = {}
	if (form.value.hasOwnProperty('id')) {
		data = await getAddressAddAndEdit(form.value);
	} else {
		data = await getAddressAddAndEdit(form.value);
	}
	if (data) {
		setTimeout(function(){
			uni.navigateBack()
		}, 2000);
	}
}

const chooseLocation = async() => {
	uni.chooseLocation({
		success: function (res) {
			form.value.address = res.address + ' ' + res.name;
			form.value.latitude = res.latitude;
			form.value.longitude = res.longitude;
		}
	});
	// let [error, res] = await uni.chooseLocation();
	// if (res) {
	// 	form.value.address = res.address + ' ' + res.name;
	// 	form.value.latitude = res.latitude;
	// 	form.value.longitude = res.longitude;
	// }
}

</script>

<style lang="scss" scoped>
$address-form-padding: $spacing-row-lg;
$address-form-label-width: 200rpx;
$address-form-radio-padding-y: 10rpx;
$address-form-radio-padding-x: $spacing-row-lg;
$address-form-radio-gap: 10rpx;
$address-form-radio-border-width: 2rpx;
$address-form-btn-height: 90rpx;
$address-form-btn-width: 85%;

.address-form {
	--address-form-label-width: #{$address-form-label-width};
	--address-form-btn-height: #{$address-form-btn-height};
	--address-form-btn-width: #{$address-form-btn-width};

	display: flex;
	flex-direction: column;
	width: 100%;
	height: 100%;
	padding: $address-form-padding;
	color: $text-color-base;

	&__field {
		display: flex;
		align-items: center;
		width: 100%;
	}

	&__label {
		flex-shrink: 0;
		width: var(--address-form-label-width);
		font-size: $font-size-lg;
		font-weight: 500;
	}

	&__input {
		flex: 1;
		display: flex;
		align-items: center;
	}

	&__radio-group {
		display: flex;
		gap: $address-form-radio-gap;
	}

	&__radio {
		padding: $address-form-radio-padding-y $address-form-radio-padding-x;
		border: $address-form-radio-border-width solid $text-color-assist;
		border-radius: $border-radius-base;
		color: $text-color-assist;
		font-size: $font-size-base;

		&--checked {
			border-color: $color-primary;
			background-color: $color-primary;
			color: $text-color-white;
		}
	}

	&__actions {
		flex: 1;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	&__btn {
		display: flex;
		align-items: center;
		justify-content: center;
		width: var(--address-form-btn-width);
		height: var(--address-form-btn-height);
		font-size: $font-size-base;
	}
}
</style>
