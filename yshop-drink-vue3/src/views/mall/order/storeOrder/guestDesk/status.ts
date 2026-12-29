export type DeskTone = 'pending' | 'preparing' | 'done' | 'danger'

export const preparationTone = {
  PENDING: 'pending',
  PREPARING: 'preparing',
  READY: 'done',
  COMPLETED: 'done',
  CANCELED: 'danger'
} as const

export const paymentMethodLabels = {
  cash: 'Tiền mặt',
  bank_transfer: 'Chuyển khoản',
  mixed: 'Nhiều phương thức',
  vietqr_simulated: 'VietQR mô phỏng'
} as const

/** Lời nhắc trước khi ghi nhận tiền khách đã chuyển vào tài khoản của quán. */
export const transferPrompt = (amount: string, orderId: string) =>
  `Tài khoản ngân hàng của quán đã nhận đúng ${amount} cho đơn ${orderId}? Kiểm tra trong ứng dụng ngân hàng trước khi xác nhận.`

/** Tiền mặt và chuyển khoản do quầy trả lại. VietQR hoàn qua bước đối soát riêng. */
export const paymentLabel = (order: { paymentStatus: string; paymentMethod?: string; refunded?: string }) =>
  ({
    UNPAID: 'Chưa thanh toán',
    PARTIALLY_PAID: 'Đã thu một phần',
    PAID: order.refunded ? 'Đã hoàn một phần' : 'Đã thanh toán',
    REFUNDED: 'Đã hoàn tiền',
    REFUND_REVIEW: order.paymentMethod === 'vietqr_simulated' ? 'Chờ đối soát hoàn tiền' : 'Chờ hoàn tiền'
  })[order.paymentStatus] ?? 'Chưa rõ'

/** Còn tiền phải thu, kể cả đơn đã thu một phần. */
export const owes = (order: { paymentStatus: string }) =>
  order.paymentStatus === 'UNPAID' || order.paymentStatus === 'PARTIALLY_PAID'

/** Số còn phải thu. Đơn chưa tách tiền thì là cả đơn. */
export const amountDue = (order: { total: string; remaining?: string }) => order.remaining ?? order.total

/** Số còn phải trả khách khi hủy: đã thu trừ phần đã hoàn từng món. */
export const amountToReturn = (order: { total: string; collected?: string; refunded?: string }) =>
  String(BigInt(order.collected ?? order.total) - BigInt(order.refunded ?? '0'))

/** Đơn đã hủy nhưng quầy chưa trả lại tiền cho khách. */
export const awaitsRefund = (order: { paymentStatus: string; paymentMethod?: string }) =>
  order.paymentStatus === 'REFUND_REVIEW' && order.paymentMethod !== 'vietqr_simulated'

/** Nơi nhận món: tên bàn, hoặc "Mang đi" kèm số gọi món. */
export const placeName = (order: { serviceMode?: string | null; tableLabel: string; numberId: number }) =>
  order.serviceMode === 'PICKUP' ? `Mang đi #${order.numberId}` : order.tableLabel

/** Trống khi đơn vẫn ở bàn gốc. */
export const movedFrom = (order: { originalTableLabel?: string }) =>
  order.originalTableLabel ? `Chuyển từ ${order.originalTableLabel}` : ''

export const sourceLabels = { QR: 'Khách quét QR', COUNTER: 'Nhân viên nhập', WEB: 'Giao hàng' } as const

export const paymentTone = {
  UNPAID: 'pending',
  PARTIALLY_PAID: 'pending',
  PAID: 'done',
  REFUNDED: 'danger',
  REFUND_REVIEW: 'pending'
} as const
