import request from '@/config/axios'

export interface VietQrReview {
  id: number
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
