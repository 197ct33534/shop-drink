import request from '@/config/axios'
import type { GuestDeskOrder } from './guest'

/** Trống; còn món chưa giao; đã giao hết nhưng còn tiền chưa thu; đã giao và đã thu, chờ dọn bàn. */
export type DeskTableState = 'EMPTY' | 'SERVING' | 'UNPAID' | 'AWAITING_CLEAR'

export interface DeskTable {
  id: number
  label: string
  /** Bàn đã tắt chỉ hiện khi vẫn còn khách. */
  enabled: boolean
  state: DeskTableState
  orderCount: number
  unservedOrders: number
  unpaidOrders: number
  /** Tổng còn phải thu, có thể lớn hơn 0 cả khi còn món chưa giao. */
  due: string
  /** Phần chưa thu của đơn tồn từ ngày trước, không nằm trong `due`. */
  oldDue: string
  since: string | null
}

export interface DeskTableMove {
  orderId: number
  kind: 'MOVE' | 'MERGE'
  fromLabel: string
  toLabel: string
  actor: string | null
  movedAt: Date
}

export interface DeskTableDetail {
  table: DeskTable
  orders: GuestDeskOrder[]
  moves: DeskTableMove[]
  /** Đơn tồn từ ngày trước chưa thu. "Thu cả bàn" bỏ qua, phải chọn từng đơn. */
  oldOrderIds: number[]
}

export interface DeskTableMoveRequest {
  shopId: number
  fromTableId: number
  toTableId: number
  /** Mọi đơn đang thấy ở bàn. Máy chủ từ chối nếu danh sách đã khác. */
  seenOrderIds: number[]
  orderIds: number[]
  /** Bắt buộc là true khi bàn chuyển tới đang có khách. */
  merge: boolean
}

export interface DeskTableCollectRequest {
  shopId: number
  tableId: number
  orderIds: number[]
  amount: string
  tendered?: string
  method: 'cash' | 'bank_transfer'
}

const route = '/order/store-order/desk-tables'

export const getDeskTables = (shopId: number, silent = false) =>
  request.get<DeskTable[]>({ url: route, params: { shopId }, silent })

export const getDeskTable = (shopId: number, tableId: number, silent = false) =>
  request.get<DeskTableDetail>({ url: route + '/detail', params: { shopId, tableId }, silent })

export const moveDeskTable = (data: DeskTableMoveRequest & { requestId: string }) =>
  request.post<{ kind: 'MOVE' | 'MERGE'; toLabel: string; orderIds: number[] }>({ url: route + '/move', data })

export const clearDeskTable = (shopId: number, tableId: number, seenOrderIds: number[]) =>
  request.post<boolean>({ url: route + '/clear', data: { shopId, tableId, seenOrderIds } })

/** Thu một lần cho nhiều đơn. Lỗi thì không đơn nào được ghi. */
export const collectDeskTable = (data: DeskTableCollectRequest & { requestId: string }) =>
  request.post<{ id: number; amount: string; tendered: string | null; change: string | null }>({ url: route + '/collect', data })
