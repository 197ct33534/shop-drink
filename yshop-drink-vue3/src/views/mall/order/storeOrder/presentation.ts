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
