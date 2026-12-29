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

/** PARTIALLY_PAID: đơn tách tiền, mới thu một phần. */
export type GuestPaymentStatus = 'UNPAID' | 'PARTIALLY_PAID' | 'PAID' | 'REFUNDED' | 'REFUND_REVIEW'
export type GuestPaymentMethod = 'cash' | 'bank_transfer' | 'mixed' | 'vietqr_simulated'
export type GuestRefundMethod = 'cash' | 'bank_transfer'
/** as_paid: trả mỗi người theo đúng cách người đó đã trả. */
export type GuestRefundChoice = GuestRefundMethod | 'as_paid'
export type GuestPreparationStatus = 'PENDING' | 'PREPARING' | 'READY' | 'COMPLETED' | 'CANCELED'

interface GuestOrderItem {
  title: string
  quantity: number
  sku: string
  options: string[]
  note?: string | null
  unitPrice: string
  /** Số ly đã hoàn trong `quantity`, không phải pha nữa. */
  returned?: number
}

export interface GuestDeskOrder {
  id: number
  orderId: string
  numberId: number
  shopId: number
  /** Trống với đơn mang đi. Khi đó `tableLabel` là "Mang đi". */
  tableId: number | null
  tableLabel: string
  /** Bàn gốc, chỉ có khi đơn đã được chuyển bàn. `tableLabel` khi đó là bàn đang phục vụ. */
  originalTableLabel?: string
  /** Trống với đơn cũ chưa phân loại. */
  orderSource?: 'QR' | 'COUNTER' | null
  serviceMode?: 'DINE_IN' | 'PICKUP' | null
  currency: string
  total: string
  /** Chỉ có khi đơn được tách tiền: đã thu, còn lại, và số đã thu theo từng phương thức. */
  collected?: string
  remaining?: string
  collectedBy?: { method: GuestRefundMethod; amount: string }[]
  /** Tổng đã trả lại khách, chỉ có khi đã hoàn. */
  refunded?: string
  preparationStatus: GuestPreparationStatus
  paymentStatus: GuestPaymentStatus
  paymentMethod: GuestPaymentMethod
  createTime: Date
  items?: GuestOrderItem[]
}

interface GuestOrderQuery {
  shopId: number
  tableId?: number
  source?: 'QR' | 'COUNTER' | ''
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
  /** Tiền khách đưa và tiền thối, trống khi thu ngân không nhập. */
  tendered: string | null
  change: string | null
  paymentStatus: 'PAID'
  paymentMethod: 'cash' | 'bank_transfer'
  paidAt: string
}

export const confirmGuestCash = (id: number, shopId: number, amount: string, tendered?: string) =>
  request.put<GuestCapture>({ url: route + '/guest-cash', data: { id, shopId, amount, tendered } })

export const confirmGuestTransfer = (id: number, shopId: number, amount: string) =>
  request.put<GuestCapture>({ url: route + '/guest-transfer', data: { id, shopId, amount } })

export const getGuestOrderHistory = (params: GuestOrderQuery, silent = false) =>
  request.get<{ list: GuestDeskOrder[]; total: number }>({ url: route + '/guest-history', params, silent })

export const exportGuestOrderHistory = (params: Pick<GuestOrderQuery, 'shopId' | 'tableId'>) =>
  request.download<Blob>({ url: route + '/guest-history/export-excel', params })

/** Mọi đơn quầy phục vụ, gồm cả đơn nhân viên nhập. */
export const exportDeskHistory = (params: Pick<GuestOrderQuery, 'shopId' | 'tableId' | 'source'>) =>
  request.download<Blob>({ url: route + '/desk-history/export-excel', params })

export interface GuestCancelResult {
  id: number
  preparationStatus: 'CANCELED'
  paymentStatus: Exclude<GuestPaymentStatus, 'PAID' | 'PARTIALLY_PAID'>
  refundedAmount: string
  refundMethod: GuestRefundMethod | 'mixed' | null
  refundedAt: string | null
  canceledAt: string
  reason: string
  restocked: boolean
}

export interface GuestRefundRequest {
  id: number
  shopId: number
  amount: string
  refundMethod: GuestRefundChoice
}

/** Ghi nhận đã trả tiền cho khách của đơn đã hủy trước đó. */
export const confirmGuestRefund = (data: GuestRefundRequest) =>
  request.put<GuestCancelResult>({ url: route + '/guest-refund', data })

export const cancelGuestOrder = (data: {
  id: number
  shopId: number
  reason: string
  expectedPaymentStatus: Exclude<GuestPaymentStatus, 'REFUNDED' | 'REFUND_REVIEW'>
  /** Số đã thu đang thấy, bắt buộc với đơn mới thu một phần. */
  expectedCollected?: string
  /** Tổng đã hoàn từng món đang thấy, bắt buộc với đơn đã hoàn một phần. */
  expectedRefunded?: string
  expectedPreparationStatus: Exclude<GuestPreparationStatus, 'CANCELED'>
  /** Chỉ gửi khi đã trả tiền cho khách. Bỏ trống thì đơn chờ hoàn tiền. */
  refundMethod?: GuestRefundChoice
}) => request.put<GuestCancelResult>({ url: route + '/guest-cancel', data })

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
  /** Cùng số tiền trên, tách theo nguồn đơn. */
  sources: { source: 'QR' | 'COUNTER' | 'WEB'; cash: GuestShiftTotals; transfer: GuestShiftTotals }[]
  vietQr?: {
    settled: string
    settledCount: number
    review: string
    reviewCount: number
    simulated: boolean
  }
}

export const getGuestCashShift = (shopId: number, from: string, to: string) =>
  request.get<GuestCashShift>({ url: route + '/guest-cash-shift', params: { shopId, from, to } })
