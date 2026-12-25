const DEV_API_URL = 'http://localhost:48081/app-api'
// App và Mini Program phải khai báo địa chỉ API của quán khi build, ví dụ VITE_MALL_API_URL=https://ten-mien/app-api.
// Để trống thì không gọi được API, tránh gửi dữ liệu khách sang máy chủ khác. Bản H5 luôn dùng cùng tên miền.
const PROD_API_URL = import.meta.env.VITE_MALL_API_URL || ''

// #ifdef H5
export const VUE_APP_API_URL =
  process.env.NODE_ENV === 'development' ? DEV_API_URL : location.origin + '/app-api'
// #endif

// #ifdef APP-PLUS || MP-WEIXIN
export const VUE_APP_API_URL =
  process.env.NODE_ENV === 'development' ? DEV_API_URL : PROD_API_URL
// #endif

export const VUE_APP_UPLOAD_URL = VUE_APP_API_URL + '/infra/file/upload'
// Điền App ID của quán nếu dùng đăng nhập WeChat. Để trống thì không chuyển hướng sang WeChat.
export const APP_ID = ''

const orderListStatus = {}

// -1:申请退款
// -2:退货成功
// 0:待发货；
// 1:待收货；
// 2:已收货；
// 3:待评价；
// -1:已退款

export const orderStatus = {
  0: 'Chưa thanh toán',
  1: 'Chờ gửi',
  2: 'Chờ nhận',
  3: 'Chờ đánh giá',
  4: 'Hoàn tất',
  5: 'Đang hoàn tiền',
  6: 'Đã hoàn tiền',
  7: 'Hoàn tiền',
}

export const orderReStatus = {
  0: 'Chờ thanh toán',
  // 1: '等待卖家发货',
  1: 'Đã gửi hàng',
  2: 'Chờ bạn đánh giá',
  3: 'Đơn đã hoàn tất',
  4: 'Đang hoàn tiền',
  5: 'Đã hoàn tiền',
  6: 'Đã hoàn tiền',
}

// export const orderReStatus = {
//   0: '等待买家付款',
//   1: '等待卖家发货',
//   2: '卖家已发货',
//   3: '等待买家待评价',
//   4: '订单已完成',
//   5: '订单退款中',
//   6: '订单已退款',
//   7: '退款已完成',
// }
