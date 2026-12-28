import request from '@/config/axios'
import type { GuestOrderShop, GuestPaymentStatus, GuestRefundMethod } from './guest'

export interface SplitPayment {
  seq: number
  paymentMethod: GuestRefundMethod
  /** Tiền món trước giảm giá, phần giảm giá và số đã thu. */
  subtotal: string
  discount: string
  amount: string
  tendered: string | null
  change: string | null
  cashier: string | null
  paidAt: number
  items: { lineId: number; name: string; quantity: number }[]
}

export interface SplitOrderDetail {
  id: number
  orderId: string
  numberId: number
  paymentStatus: GuestPaymentStatus
  subtotal: string
  discount: string
  total: string
  collected: string
  remaining: string
  /** Chi nhánh đã bật tách tiền và đơn còn tiền phải thu. */
  splittable: boolean
  lines: {
    id: number
    name: string
    options: string[]
    note: string | null
    unitPrice: string
    quantity: number
    paidQuantity: number
  }[]
  payments: SplitPayment[]
}

export interface SplitCollectRequest {
  id: number
  shopId: number
  lines: { lineId: number; quantity: number }[]
  /** Số tiền đang hiện trên màn hình. Máy chủ tính lại và từ chối nếu khác. */
  amount: string
  /** Số đã thu đang hiện trên màn hình. Máy chủ từ chối nếu đơn vừa được thu thêm. */
  collected: string
  tendered?: string
  method: GuestRefundMethod
}

const route = '/order/store-order/split-payment'

/** Chi nhánh đã bật tách tiền. Rỗng khi chưa bật, màn hình không hiện nút. */
export const getSplitShops = () => request.get<GuestOrderShop[]>({ url: route + '/shops', silent: true })

export const getSplitOrder = (id: number, shopId: number) =>
  request.get<SplitOrderDetail>({ url: route, params: { id, shopId } })

export const collectSplitPayment = (data: SplitCollectRequest & { requestId: string }) =>
  request.post<{ id: number; paymentStatus: GuestPaymentStatus; collected: string; remaining: string; payment: SplitPayment }>({
    url: route + '/collect',
    data
  })
