import request from '@/config/axios'
import type { GuestPaymentStatus, GuestPreparationStatus, GuestRefundMethod } from './guest'

export interface PartialRefund {
  seq: number
  paymentSeq: number | null
  paymentMethod: GuestRefundMethod
  amount: string
  reason: string
  cashier: string | null
  refundedAt: number
  items: { lineId: number; name: string; quantity: number }[]
}

/** Phần một khách đã trả trong đơn tách tiền. Đơn khác chỉ có một phần là cả đơn, khi đó `paymentSeq` trống. */
export interface RefundSource {
  paymentSeq: number | null
  paymentMethod: GuestRefundMethod | 'mixed'
  paidAt: number | null
  subtotal: string
  discount: string
  amount: string
  refunded: string
  lines: {
    id: number
    name: string
    options: string[]
    note: string | null
    unitPrice: string
    quantity: number
    returned: number
  }[]
}

export interface RefundableOrder {
  id: number
  orderId: string
  numberId: number
  preparationStatus: GuestPreparationStatus
  paymentStatus: GuestPaymentStatus
  total: string
  refunded: string
  refundable: boolean
  sources: RefundSource[]
  refunds: PartialRefund[]
}

export interface PartialRefundRequest {
  id: number
  shopId: number
  paymentSeq?: number
  lines: { lineId: number; quantity: number }[]
  /** Số tiền đang hiện trên màn hình. Máy chủ tính lại và từ chối nếu khác. */
  amount: string
  /** Tổng đã hoàn đang hiện trên màn hình. Máy chủ từ chối nếu người khác vừa hoàn thêm. */
  refunded: string
  method: GuestRefundMethod
  reason: string
}

const route = '/order/store-order/partial-refund'

export const getRefundableOrder = (id: number, shopId: number) =>
  request.get<RefundableOrder>({ url: route, params: { id, shopId } })

/** Chỉ gọi sau khi đã đưa hoặc chuyển tiền cho khách. */
export const refundItems = (data: PartialRefundRequest & { requestId: string }) =>
  request.post<{ id: number; refunded: string; restocked: boolean; refund: PartialRefund }>({ url: route, data })
