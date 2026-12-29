import request from '@/config/axios'
import type { CupLabel } from '@/views/mall/order/storeOrder/cupLabels'

export interface GuestLabelJob extends CupLabel {
  id: number
  orderId: string | number
  status: GuestLabelStatus
  attempt: number
  /** Số tem đơn còn lại. Ít hơn `totalCups` in trên tem khi có ly đã hoàn. */
  labelCount: number
}

export type GuestLabelStatus = 'PENDING' | 'UNKNOWN' | 'PRINTED' | 'FAILED'
export type GuestLabelAction = 'CLAIM' | 'CONFIRM' | 'FAIL' | 'RETRY'

export const getGuestLabelQueue = (
  params: { shopId: number; orderId?: GuestLabelJob['orderId']; pageNo: number; pageSize: number },
  silent = false
) =>
  request.get<{ list: GuestLabelJob[]; total: number }>({
    url: '/order/store-order/guest-label-queue',
    params,
    silent
  })

export const setGuestLabelState = (data: {
  id: number
  shopId: number
  attempt: number
  action: GuestLabelAction
  reason?: string
}, silent = false) => request.put<Pick<GuestLabelJob, 'id' | 'status' | 'attempt'>>({
  url: '/order/store-order/guest-label-state',
  data,
  silent
})
