import request from '@/config/axios'

export interface VietQrReview {
  id: number
  /** Số gọi món, trống khi không tra ra đơn. */
  orderNumber?: number
  orderCode?: string
  reference: string
  amount: string
  expectedAmount?: string
  currency: string
  reason: string
  receivedAt: Date
  reviewed: boolean
  reviewReason?: string
  reviewedAt?: Date
}

const route = '/order/store-order/guest-vietqr-review'

export type VietQrMode = 'off' | 'simulated' | 'payos'

export const getVietQrMode = () => request.get<VietQrMode>({ url: route + '/mode', silent: true })

/** Mã payOS mãi chưa hỏi lại được, tiền có thể đã vào mà hệ thống chưa biết. */
export interface UnverifiedTransfer {
  orderCode: string
  orderNumber: number | null
  amount: string
  createdAt: number
}

export const getUnverifiedTransfers = (shopId: number) =>
  request.get<UnverifiedTransfer[]>({ url: route + '/unverified', params: { shopId }, silent: true })

export const getVietQrReviews = (shopId: number, pageNo: number, pageSize: number, reviewed?: boolean) =>
  request.get<{ list: VietQrReview[]; total: number }>({
    url: route,
    params: { shopId, pageNo, pageSize, reviewed }
  })

export const markVietQrReviewed = (id: number, shopId: number, reason: string) =>
  request.put<Pick<VietQrReview, 'id' | 'reviewed' | 'reviewReason' | 'reviewedAt'>>({
    url: route,
    data: { id, shopId, reason }
  })
