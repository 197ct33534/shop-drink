<template>
	<layout>
		<uv-navbar
		  :fixed="false"
		  :title="title"
		  left-arrow
		  @leftClick="$onClickLeft"
		/>
		<view class="login-page">
		<view class="login-page__form">
			<view class="login-page__title">Chào bạn</view>
			
			<input class="login-page__input u-border-bottom" type="text" v-model="mobile" placeholder="Nhập số điện thoại" />
			<view class="login-page__tips">Nếu bạn chưa có tài khoản, quán sẽ tạo tài khoản sau khi xác minh số điện thoại.</view>

			<view class="login-page__captcha-row">
				<view class="login-page__captcha-col">
					<input class="login-page__input login-page__input--captcha u-border-bottom" type="number" v-model="captcha" placeholder="Nhập mã OTP" />
				</view>
				<view class="login-page__captcha-col">
					<button
						class="login-page__btn login-page__btn--captcha"
						:class="{ 'login-page__btn--active': isCaptchaBtnActive }"
						@tap="getCaptcha"
					>
						{{captchaText}}
						<uv-code start-text="Gửi mã" end-text="Gửi mã" change-text="Gửi lại sau Xs" :seconds="seconds" @end="endCaptcha" @start="startCaptcha" ref="uCode" @change="changeCapcha"></uv-code>
					</button>
				</view>
			</view>
			
			<button @tap="submit" type="primary" class="login-page__btn login-page__btn--submit login-page__btn--active">Đăng nhập</button>
			
		</view>
		<view class="login-page__footer">
			<view class="login-page__oauth">
				<!-- #ifdef MP-WEIXIN -->
				<button type="primary" size="default" class="login-page__wechat-btn" open-type="getPhoneNumber" @getphonenumber="loginForWechatMini">
					Đăng nhập nhanh bằng số điện thoại
				</button>
				<!-- #endif -->
			</view>
			<view class="login-page__agreement">
					<radio value="isChecked" @tap.stop="onChange" />
					Tôi đã đọc và đồng ý với
					<text class="login-page__link" @tap="serv(29,'Điều khoản sử dụng')">Điều khoản sử dụng</text> và
						<text class="login-page__link" @tap="serv(30,'Chính sách bảo mật')">Chính sách bảo mật</text>
			</view>
		</view>
		<uv-toast ref="uToast"></uv-toast>
	</view>
	</layout>
</template>

<script setup>
import {
  ref,
  computed
} from 'vue'
import { onLoad,onShow } from '@dcloudio/uni-app'
import { useMainStore } from '@/store/store'
import {
  userAuthSession,
  userLoginForWechatMini,
  smsSend,
  userLogin
} from '@/api/auth'
import * as util  from '@/utils/util'
const testMobible = value => /^0[35789]\d{8}$/.test(value)
const main = useMainStore()
const title = ref('Đăng nhập')
const mobile = ref('')
const captcha = ref('')
const captchaText = ref('Gửi mã')	
const password = ref('')
const seconds = ref(60)
const isChecked = ref(false)
const openid = ref(main.openid)
const uToast = ref()
const uCode = ref()

const isCaptchaBtnActive = computed(() => {
	return Boolean(mobile.value) && captchaText.value === 'Gửi mã';
});

onShow(() => {
   
	// #ifdef MP-WEIXIN
	if(!openid.value){
		wechatMiniLogin();
	}
	
	// #endif
})


const wechatMiniLogin = () => {
	//this.$u.toast('登录中');
	uni.login({
		provider: 'weixin'
	}).then(async (res) => {
		let data = await userAuthSession({
			code: res.code
		});
		if (data) {
			console.log('data.openId001:',data.openId)
			main.SET_OPENID(data.openId)
			openid.value = data.openId
		}
	});
}



const loginForWechatMini = async (e) => {
	if(!isChecked.value){
		uToast.value.show({
			message: 'Bạn cần đồng ý với điều khoản và chính sách bảo mật',
			type: 'error'
		});
		return
	}
	if (e.detail.encryptedData && e.detail.iv) {
		let data = await userLoginForWechatMini({
			encryptedData: e.detail.encryptedData,
			iv: e.detail.iv,
			openid: openid.value
		});
		if (data) {
			main.SET_MEMBER(data.userInfo);
			main.SET_TOKEN(data.accessToken);
			uToast.value.show({
				title: 'Đăng nhập thành công',
				type: 'success'
			});
			setTimeout(function() {
				uni.navigateBack();
			}, 2000);
		}
	}
}

const getCaptcha = async () => {
			
	mobile.value = String(mobile.value || '').replace(/[\s.]/g, '').replace(/^\+?84/, '0')
	if (testMobible(mobile.value) == false) {
		uToast.value.show({
			message: 'Số điện thoại không hợp lệ',
			type: 'error'
		});
		return
	}
	
	let data = await smsSend({
		mobile: mobile.value,
		scene: 1
	});		
	if (data) {
		uCode.value.start();
		
	}
}

// 验证码开始计时	
const startCaptcha = () => {
	console.log('start')
}
// 验证码结束
const endCaptcha = () => {
	console.log('end')
	captchaText.value = 'Gửi mã';
}
const changeCapcha = (text)  => {
	console.log('change:' + text)
	captchaText.value = text;
}
// 提交
const submit = () => {
	
	mobile.value = String(mobile.value || '').replace(/[\s.]/g, '').replace(/^\+?84/, '0')
	if (testMobible(mobile.value) == false) {
		uToast.value.show({
			message: 'Số điện thoại không hợp lệ',
			type: 'error'
		});
		return
	}
	
	if(!isChecked.value){
		uToast.value.show({
			message: 'Bạn cần đồng ý với điều khoản và chính sách bảo mật',
			type: 'error'
		});
		return
	}
	
	login()

}

// 登录
const login = async () => {
	let from = 'routine'
	// #ifdef H5
	from = 'h5'
	if(util.isWeixin()){
		from = 'wechat'
	}
	
	// #endif
	let data = await userLogin({
		mobile: mobile.value,
		code: captcha.value,
		from: from,
		openid: openid.value
	})
	if (data) {
		uni.setStorage({
			key: 'userinfo',
			data: data.userInfo
		});
		uni.setStorage({
			key: 'accessToken',
			data: data.accessToken
		});
		main.SET_MEMBER(data.userInfo);
		main.SET_TOKEN(data.accessToken);
		uToast.value.show({
			message: 'Đăng nhập thành công',
			type: 'success'
		});
		setTimeout(function() {
			uni.navigateBack();
		}, 2000);
	}
}

const serv = (id,name) => {
	uni.navigateTo({
			url: '/pages-user/mine/content?id=' + id + '&name=' + name
	})
}

const onChange = () => {
	isChecked.value = !isChecked.value
}

</script>

<style lang="scss" scoped>
$login-content-width: 600rpx;
$login-title-size: 60rpx;
$login-title-margin-bottom: 100rpx;
$login-input-height: 100rpx;
$login-btn-font-size: 30rpx;
$login-btn-padding-y: 12rpx;
$login-submit-margin-top: 40rpx;
$login-oauth-padding: 80rpx;
$login-wechat-btn-bg: #1aad19;
$login-wechat-icon-width: 36rpx;
$login-wechat-icon-height: 30rpx;
$login-agreement-font-size: 20rpx;
$login-agreement-padding-y: 20rpx;
$login-agreement-padding-x: 40rpx;

.login-page {
	--login-content-width: #{$login-content-width};
	--login-input-height: #{$login-input-height};
	--login-btn-font-size: #{$login-btn-font-size};

	background-color: $text-color-white;
	font-size: $font-size-base;
	position: relative;
	height: 100%;

	&__form {
		width: var(--login-content-width);
		margin: 0 auto;
	}

	&__title {
		text-align: left;
		font-size: $login-title-size;
		font-weight: 500;
		margin-bottom: $login-title-margin-bottom;
	}

	&__input {
		text-align: left;
		margin-bottom: 10rpx;
		padding-bottom: 6rpx;

		&--captcha {
			height: var(--login-input-height);
		}
	}

	&__tips {
		color: $uv-info;
		margin: 8rpx 0 60rpx;
	}

	&__captcha-row {
		display: flex;
	}

	&__captcha-col {
		width: 50%;
	}

	&__btn {
		height: var(--login-input-height);
		border: none;
		font-size: var(--login-btn-font-size);
		padding: $login-btn-padding-y 0;
		background-color: $uv-warning-light;
		color: $uv-tips-color;

		&::after {
			border: none;
		}

		&--active {
			background-color: $uv-warning;
			color: $text-color-white;
		}

		&--submit {
			margin-top: $login-submit-margin-top;
		}
	}

	&__footer {
		bottom: 0;
	}

	&__oauth {
		padding: $login-oauth-padding;
	}

	&__wechat-btn {
		width: 100%;
		border-radius: 50rem;
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 10rpx 0;
		text-align: center;
		background-color: $login-wechat-btn-bg !important;

		image {
			width: $login-wechat-icon-width;
			height: $login-wechat-icon-height;
			margin-right: 10rpx;
			vertical-align: middle;
		}
	}

	&__agreement {
		display: flex;
		align-items: center;
		justify-content: center;
		padding: $login-agreement-padding-y $login-agreement-padding-x;
		font-size: $login-agreement-font-size;
		color: $uv-tips-color;
	}

	&__link {
		color: $uv-warning;
	}
}
</style>
