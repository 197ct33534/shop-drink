export default {
	props: {
		// 倒计时总秒数
		seconds: {
			type: [String, Number],
			default: 60
		},
		// 尚未开始时提示
		startText: {
			type: String,
			default: 'Lấy mã'
		},
		// 正在倒计时中的提示
		changeText: {
			type: String,
			default: 'Gửi lại sau X giây'
		},
		// 倒计时结束时的提示
		endText: {
			type: String,
			default: 'Gửi lại mã'
		},
		// 是否在H5刷新或各端返回再进入时继续倒计时
		keepRunning: {
			type: Boolean,
			default: false
		},
		// 为了区分多个页面，或者一个页面多个倒计时组件本地存储的继续倒计时变了
		uniqueKey: {
			type: String,
			default: ''
		},
		...uni.$uv?.props?.code
	}
}