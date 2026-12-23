export type DeskTone = 'pending' | 'preparing' | 'done' | 'danger'

export const preparationTone = {
  PENDING: 'pending',
  PREPARING: 'preparing',
  READY: 'done',
  COMPLETED: 'done',
  CANCELED: 'danger'
} as const

export const paymentTone = {
  UNPAID: 'pending',
  PAID: 'done',
  REFUNDED: 'danger',
  REFUND_REVIEW: 'pending'
} as const
