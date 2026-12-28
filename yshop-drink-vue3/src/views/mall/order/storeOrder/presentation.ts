const orderStatusLabels = new Map([
  ['已删除', 'Đã xóa'],
  ['未支付', 'Chưa thanh toán'],
  ['未发货', 'Chờ xử lý'],
  ['待收货', 'Chờ nhận món'],
  ['待评价', 'Chờ đánh giá'],
  ['已完成', 'Đã hoàn tất'],
  ['已退款', 'Đã hoàn tiền'],
  ['退款中', 'Đang hoàn tiền']
])

export function formatOrderStatus(status?: string) {
  return status ? (orderStatusLabels.get(status) ?? status) : '—'
}

const orderTypeLabels = new Map([
  ['desk', 'Tại bàn'],
  ['takeout', 'Giao hàng'],
  ['takein', 'Tự đến lấy']
])

export function formatOrderType(type?: string) {
  return type ? (orderTypeLabels.get(type) ?? type) : '—'
}

const payTypeLabels = new Map([
  ['cash', 'Tiền mặt'],
  ['bank_transfer', 'Chuyển khoản'],
  ['mixed', 'Nhiều phương thức'],
  ['vietqr_simulated', 'VietQR (mô phỏng)']
])

/** Đơn cũ có thể còn cách thanh toán của bản gốc (WeChat, Alipay, số dư): hiện chung là "Khác". */
export function formatPayType(type?: string) {
  return payTypeLabels.get(type ?? '') ?? 'Khác'
}

const orderHistoryLabels = new Map([
  ['订单生成', 'Đã tạo đơn'],
  ['订单已生成', 'Đã tạo đơn'],
  ['订单创建成功', 'Đã tạo đơn'],
  ['用户付款成功', 'Khách đã thanh toán'],
  ['订单发货', 'Đã gửi đơn đi giao'],
  ['用户已收货', 'Khách đã nhận món'],
  ['线下支付', 'Thanh toán tại quầy'],
  ['用户申请退款', 'Khách yêu cầu hoàn tiền'],
  ['退款成功', 'Đã hoàn tiền'],
  ['订单改价', 'Đã đổi giá đơn'],
  ['删除订单', 'Đã xóa đơn'],
  ['用户评价', 'Khách đã đánh giá']
])

export function formatOrderHistory(message?: string) {
  return message ? (orderHistoryLabels.get(message) ?? message) : '—'
}
