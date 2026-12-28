import request from '@/config/axios'
import type { GuestCancelResult, GuestDeskOrder, GuestPaymentStatus, GuestPreparationStatus, GuestRefundChoice, GuestRefundRequest } from './guest'

export interface GuestDeliveryOrder extends Omit<GuestDeskOrder, 'tableId' | 'tableLabel' | 'paymentStatus'> {
  address: string
  distanceMeters: number
  deliveryFee: string
  paymentStatus: GuestPaymentStatus
}

const route = '/order/store-order/guest-delivery'

export const getGuestDeliveryOrders = (params: { shopId: number; pageNo: number; pageSize: number }, silent = false) =>
  request.get<{ list: GuestDeliveryOrder[]; total: number }>({ url: route + '-history', params, silent })

export const exportGuestDeliveryOrders = (params: { shopId: number }) =>
  request.download<Blob>({ url: route + '-history/export-excel', params })

export const confirmDeliveryCash = (id: number, shopId: number, amount: string) =>
  request.put({ url: route + '-cash', data: { id, shopId, amount } })

export const confirmDeliveryTransfer = (id: number, shopId: number, amount: string) =>
  request.put({ url: route + '-transfer', data: { id, shopId, amount } })

export const setDeliveryPreparation = (id: number, shopId: number, preparationStatus: GuestPreparationStatus) =>
  request.put({ url: route + '-prepare', data: { id, shopId, preparationStatus } })

export const cancelDeliveryOrder = (data: {
  id: number
  shopId: number
  reason: string
  expectedPaymentStatus: 'UNPAID' | 'PAID'
  expectedPreparationStatus: GuestPreparationStatus
  refundMethod?: GuestRefundChoice
}) => request.put<GuestCancelResult>({ url: route + '-cancel', data })

export const confirmDeliveryRefund = (data: GuestRefundRequest) =>
  request.put<GuestCancelResult>({ url: route + '-refund', data })
