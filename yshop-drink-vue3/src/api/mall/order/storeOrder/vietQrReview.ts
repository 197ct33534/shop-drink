import request from '@/config/axios'

/** Ghi chú; tính vào đơn; trùng khoản thu ngân đã ghi tay; đã trả lại hết cho khách. */
export type VietQrAction = 'NOTE' | 'APPLY' | 'RECORDED' | 'RETURNED'
export type VietQrReturnMethod = 'cash' | 'bank_transfer'

export interface VietQrReview {
  id: number
  orderId: number | null
  /** Số gọi món, trống khi không tra ra đơn. */
  orderNumber: number | null
  orderCode: string | null
  reference: string
  amount: string
  expectedAmount: string | null
  currency: string
  /** SETTLED là đã tự ghi vào đơn. */
  outcome: 'SETTLED' | 'REVIEW'
  reason: string
  receivedAt: number
  reviewed: boolean
  reviewReason: string | null
  reviewedAt: number | null
  /** Tiền thật nên xử lý được vào sổ. Bản mô phỏng chỉ ghi chú. */
  resolvable: boolean
  /** Số đơn đó còn phải thu, trống khi đơn đã thu hoặc đã hủy. */
  due: string | null
  /** Số chuyển khoản thu ngân đã ghi tay cho đơn mà chưa nối với giao dịch nào. */
  recordedByHand: string | null
  handled: {
    action: VietQrAction
    orderNumber: number | null
    applied: string
    returned: string
    returnMethod: VietQrReturnMethod | null
    actor: string | null
  } | null
}

export interface VietQrDecision {
  action: VietQrAction
  orderId?: number
  /** Số đang hiện trên màn hình. Máy chủ từ chối nếu đơn vừa được thu thêm. */
  appliedAmount?: string
  returnedAmount?: string
  returnMethod?: VietQrReturnMethod
  reason?: string
}

/** `received` bằng tổng của matched, applied, returned, noted và pending. */
export interface VietQrDay {
  summary: {
    entries: number
    received: string
    matched: string
    applied: string
    returned: string
    noted: string
    pending: string
    /** Tiền đã ghi là chuyển khoản trả khách trong ngày. */
    sentOut: string
  }
  transactions: { list: VietQrReview[]; total: number }
}

/** Mã payOS mãi chưa hỏi lại được, tiền có thể đã vào mà hệ thống chưa biết. */
export interface UnverifiedTransfer {
  orderCode: string
  orderNumber: number | null
  amount: string
  createdAt: number
}

const route = '/order/store-order/guest-vietqr-review'

export const getVietQrStatus = () =>
  request.get<{ mode: 'off' | 'simulated' | 'payos'; pending: number }>({ url: route + '/status', silent: true })

export const getUnverifiedTransfers = (shopId: number) =>
  request.get<UnverifiedTransfer[]>({ url: route + '/unverified', params: { shopId }, silent: true })

/** Đơn còn phải thu để nhận một khoản tiền. */
export interface PayableOrder {
  id: number
  orderNumber: number
  place: string
  createdAt: number
  due: string
}

export const getPayableOrders = (shopId: number, number = '') =>
  request.get<PayableOrder[]>({ url: route + '/payable', params: { shopId, number } })

/** Trạng thái mới nhất của một khoản, để biết kết quả sau khi mất phản hồi. */
export const getVietQrReview = (id: number, shopId: number) =>
  request.get<VietQrReview>({ url: route + '/item', params: { id, shopId }, silent: true })

export const getVietQrReviews = (shopId: number, pageNo: number, pageSize: number, reviewed?: boolean) =>
  request.get<{ list: VietQrReview[]; total: number }>({
    url: route,
    params: { shopId, pageNo, pageSize, reviewed }
  })

/** `day` dạng YYYY-MM-DD theo giờ Việt Nam. */
export const getVietQrDay = (shopId: number, day: string, pageNo: number, pageSize: number) =>
  request.get<VietQrDay>({ url: route + '/day', params: { shopId, day, pageNo, pageSize } })

export const resolveVietQr = (id: number, shopId: number, decision: VietQrDecision) =>
  request.put<{ id: number; outsideShift: boolean }>({ url: route, data: { id, shopId, ...decision } })
