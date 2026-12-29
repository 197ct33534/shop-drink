import request from '@/config/axios'
import type { GuestCashShift, GuestPaymentStatus } from './guest'
import type { PartialRefund } from './partialRefund'
import type { SplitPayment } from './splitPayment'

export interface CashMovement {
  direction: 'IN' | 'OUT'
  amount: string
  reason: string
  actor: string | null
  occurredAt: number
}

export interface ShiftReport {
  id: number
  shopId: number
  status: 'OPEN' | 'CLOSED'
  openedAt: number
  openedBy: string | null
  openingCash: string
  /** Tiền mặt ở cấp ngoài, chuyển khoản nằm riêng trong `transfer`. */
  totals: GuestCashShift
  otherIn: string
  otherOut: string
  movements: CashMovement[]
  /** Tiền phải có trong két: đầu ca + tiền mặt thực thu + thu khác − chi khác. */
  expectedCash: string
  countedCash: string | null
  /** Đếm được trừ sổ. Âm là thiếu. */
  difference: string | null
  note: string | null
  closedAt: number | null
  closedBy: string | null
}

export interface CurrentShift {
  shift: ShiftReport | null
  lastClose: { countedCash: string; closedAt: number } | null
  /** Tiền mặt ghi hôm nay khi không có ca mở. */
  outside: { entries: number; net: string }
  unpaidOrders: number
  awaitingRefunds: number
  /** Chuyển khoản ghi hôm nay khi không có ca mở, gồm tiền payOS báo sau khi đóng ca. */
  outsideTransfers: { entries: number; net: string }
  /** Đơn khách đang mở mã VietQR, tiền có thể tới sau khi đóng ca. */
  openCodes: number
  /** Khoản VietQR chưa xử lý. */
  pendingTransfers: number
}

export interface OrderSlip {
  id: number
  orderId: string
  numberId: number
  kind: 'PROVISIONAL' | 'PARTIAL' | 'PAID' | 'CANCELED'
  earlierPrints: number
  printedAt: number
  shopName: string | null
  shopAddress: string | null
  shopPhone: string | null
  place: string
  createTime: number
  items: { name: string; options: string[]; note: string | null; quantity: number; unitPrice: string; lineTotal: string }[]
  subtotal: string
  discount: string
  total: string
  paymentStatus: GuestPaymentStatus
  paymentMethod: string | null
  paidAt: number | null
  tendered: string | null
  change: string | null
  cashier: string | null
  /** Chỉ có khi đơn được tách tiền. */
  collected?: string
  remaining?: string
  payments?: Omit<SplitPayment, 'items'>[]
  /** Chỉ có khi đã hoàn từng món. `refunded` gồm cả khoản hoàn khi hủy đơn. */
  refunded?: string
  refunds?: Pick<PartialRefund, 'paymentMethod' | 'amount' | 'items'>[]
  /** Chỉ có ở phiếu của một khách trong đơn tách tiền. Khi đó món và tiền là của riêng khách đó. */
  paymentSeq?: number
}

/** Một phiếu cho nhiều đơn của một bàn. */
export interface TableSlip extends Pick<OrderSlip,
  'earlierPrints' | 'printedAt' | 'shopName' | 'shopAddress' | 'shopPhone' | 'place' | 'subtotal' | 'discount' | 'total' | 'refunded'> {
  /** Mọi đơn trên phiếu đã thu đủ. */
  settled: boolean
  collected: string
  remaining: string
  orders: (Pick<OrderSlip, 'id' | 'orderId' | 'numberId' | 'createTime' | 'items' | 'subtotal' | 'discount' | 'total' | 'refunded' | 'refunds'> & {
    collected: string
    remaining: string
  })[]
  receipts: {
    paymentMethod: string
    amount: string
    tendered: string | null
    change: string | null
    cashier: string | null
    paidAt: number
    /** Số nhận món của các đơn thu trong lần này. */
    numbers: number[]
  }[]
}

const route = '/order/store-order/cash-shift'

export const getCurrentShift = (shopId: number, silent = false) =>
  request.get<CurrentShift>({ url: route + '/current', params: { shopId }, silent })

export const getShiftHistory = (params: { shopId: number; pageNo: number; pageSize: number }) =>
  request.get<{ list: ShiftReport[]; total: number }>({ url: route + '/history', params })

export const openShift = (shopId: number, openingCash: string) =>
  request.post<ShiftReport>({ url: route + '/open', data: { shopId, openingCash } })

export const addMovement = (data: {
  shopId: number
  shiftId: number
  direction: 'IN' | 'OUT'
  amount: string
  reason: string
  requestId: string
}) => request.post<ShiftReport>({ url: route + '/movement', data })

export const closeShift = (data: {
  shopId: number
  shiftId: number
  countedCash: string
  expectedCash: string
  note?: string
}) => request.post<ShiftReport>({ url: route + '/close', data })

/** Lấy phiếu từ dữ liệu đã lưu và ghi nhận một lượt in. Không thay đổi đơn hay sổ thu. */
export const printOrderSlip = (id: number, shopId: number, paymentSeq?: number) =>
  request.post<OrderSlip>({ url: '/order/store-order/order-slip/print', data: { id, shopId, paymentSeq } })

export const printTableSlip = (shopId: number, tableId: number, orderIds: number[]) =>
  request.post<TableSlip>({ url: '/order/store-order/order-slip/print-table', data: { shopId, tableId, orderIds } })
