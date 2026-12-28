import request from '@/config/axios'

export interface GuestOrderShop {
  id: number
  name: string
}

export interface GuestOrderTable {
  id: number
  label: string
  enabled: boolean
}

export type GuestPaymentStatus = 'UNPAID' | 'PAID' | 'REFUNDED' | 'REFUND_REVIEW'
export type GuestPaymentMethod = 'cash' | 'bank_transfer' | 'vietqr_simulated'
export type GuestPreparationStatus = 'PENDING' | 'PREPARING' | 'READY' | 'COMPLETED' | 'CANCELED'

interface GuestOrderItem {
  title: string
  quantity: number
  sku: string
  options: string[]
  note?: string | null
  unitPrice: string
}

export interface GuestDeskOrder {
  id: number
  orderId: string
  numberId: number
  shopId: number
  /** Trống với đơn mang đi. Khi đó `tableLabel` là "Mang đi". */
  tableId: number | null
  tableLabel: string
  /** Trống với đơn cũ chưa phân loại. */
  orderSource?: 'QR' | 'COUNTER' | null
  serviceMode?: 'DINE_IN' | 'PICKUP' | null
  currency: string
  total: string
  preparationStatus: GuestPreparationStatus
  paymentStatus: GuestPaymentStatus
  paymentMethod: GuestPaymentMethod
  createTime: Date
  items?: GuestOrderItem[]
}

interface GuestOrderQuery {
  shopId: number
  tableId?: number
  pageNo: number
  pageSize: number
}

const route = '/order/store-order'

export const getGuestOrderShops = () =>
  request.get<GuestOrderShop[]>({ url: route + '/guest-shops' })

export const getGuestOrderTables = (shopId: number) =>
  request.get<GuestOrderTable[]>({ url: route + '/guest-tables', params: { shopId } })

export const getGuestUnpaidOrders = (params: GuestOrderQuery, silent = false) =>
  request.get<{ list: GuestDeskOrder[]; total: number }>({ url: route + '/guest-unpaid', params, silent })

export const getGuestPreparationQueue = (params: GuestOrderQuery, silent = false) =>
  request.get<{ list: GuestDeskOrder[]; total: number }>({ url: route + '/guest-queue', params, silent })

export const setGuestPreparationStatus = (
  id: number,
  shopId: number,
  preparationStatus: GuestPreparationStatus
) => request.put<{ id: number; preparationStatus: GuestPreparationStatus }>({
  url: route + '/guest-prepare',
  data: { id, shopId, preparationStatus }
})

interface GuestCapture {
  id: number
  currency: 'VND'
  amount: string
  paymentStatus: 'PAID'
  paymentMethod: 'cash' | 'bank_transfer'
  paidAt: string
}

export const confirmGuestCash = (id: number, shopId: number, amount: string) =>
  request.put<GuestCapture>({ url: route + '/guest-cash', data: { id, shopId, amount } })

export const confirmGuestTransfer = (id: number, shopId: number, amount: string) =>
  request.put<GuestCapture>({ url: route + '/guest-transfer', data: { id, shopId, amount } })

export const getGuestOrderHistory = (params: GuestOrderQuery, silent = false) =>
  request.get<{ list: GuestDeskOrder[]; total: number }>({ url: route + '/guest-history', params, silent })

export const exportGuestOrderHistory = (params: Pick<GuestOrderQuery, 'shopId' | 'tableId'>) =>
  request.download<Blob>({ url: route + '/guest-history/export-excel', params })

export const cancelGuestOrder = (data: {
  id: number
  shopId: number
  reason: string
  expectedPaymentStatus: Exclude<GuestPaymentStatus, 'REFUNDED' | 'REFUND_REVIEW'>
  expectedPreparationStatus: Exclude<GuestPreparationStatus, 'CANCELED'>
}) =>
  request.put<{
    id: number
    preparationStatus: 'CANCELED'
    paymentStatus: Exclude<GuestPaymentStatus, 'PAID'>
    refundedAmount: string
    canceledAt: string
    reason: string
  }>({ url: route + '/guest-cancel', data })

interface GuestShiftTotals {
  gross: string
  refund: string
  net: string
  captureCount: number
  refundCount: number
}

/** Các số ở cấp ngoài chỉ là tiền mặt. Chuyển khoản nằm riêng trong `transfer`. */
export interface GuestCashShift extends GuestShiftTotals {
  shopId: number
  from: string
  to: string
  currency: 'VND'
  transfer: GuestShiftTotals
  vietQr?: {
    settled: string
    settledCount: number
    review: string
    reviewCount: number
    simulated: true
  }
}

export const getGuestCashShift = (shopId: number, from: string, to: string) =>
  request.get<GuestCashShift>({ url: route + '/guest-cash-shift', params: { shopId, from, to } })
