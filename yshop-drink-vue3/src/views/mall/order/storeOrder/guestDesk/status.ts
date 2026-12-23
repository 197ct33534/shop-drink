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
  vietqr_simulated: 'VietQR mô phỏng'
} as const

/** Lời nhắc trước khi ghi nhận tiền khách đã chuyển vào tài khoản của quán. */
export const transferPrompt = (amount: string, orderId: string) =>
  `Tài khoản ngân hàng của quán đã nhận đúng ${amount} cho đơn ${orderId}? Kiểm tra trong ứng dụng ngân hàng trước khi xác nhận.`

export const paymentTone = {
  UNPAID: 'pending',
  PAID: 'done',
  REFUNDED: 'danger',
  REFUND_REVIEW: 'pending'
} as const
