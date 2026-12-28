import request from '@/config/axios'
import type { GuestOrderShop, GuestPaymentStatus, GuestPreparationStatus } from './guest'

export type ServiceMode = 'DINE_IN' | 'PICKUP'

export interface CounterVariant {
  /** Rỗng với món không có tùy chọn. */
  sku: string
  price: string
  stock: number
}

export interface CounterItem {
  id: number
  name: string
  image: string
  groups: { name: string; values: string[] }[]
  variants: CounterVariant[]
}

export interface CounterMenu {
  shopId: number
  currency: 'VND'
  categories: { id: number; name: string; items: CounterItem[] }[]
}

export interface CounterOrderLine {
  productId: number
  sku: string
  quantity: number
  note?: string
}

export interface CounterQuoteRequest {
  shopId: number
  serviceMode: ServiceMode
  tableId?: number
  items: CounterOrderLine[]
}

export interface CounterQuote {
  items: { productId: number; sku: string; quantity: number; unitPrice: string; note?: string | null }[]
  total: string
}

export interface CounterCreateRequest extends CounterQuoteRequest {
  requestId: string
  expectedTotal: string
}

export interface CounterOrder {
  id: number
  orderId: string
  numberId: number
  shopId: number
  serviceMode: ServiceMode
  tableId: number | null
  tableLabel: string
  currency: 'VND'
  total: string
  preparationStatus: GuestPreparationStatus
  paymentStatus: GuestPaymentStatus
  /** Chỉ có khi đơn được tách tiền. */
  remaining?: string
}

const route = '/order/store-order'

/** Chi nhánh đã bật bán tại quầy. Rỗng khi chưa bật, màn hình không hiện tab. */
export const getCounterShops = () =>
  request.get<GuestOrderShop[]>({ url: route + '/counter-shops', silent: true })

export const getCounterMenu = (shopId: number) =>
  request.get<CounterMenu>({ url: route + '/counter-menu', params: { shopId }, silent: true })

// Màn bán hàng tự báo lỗi ngay tại giỏ, và cần mã lỗi để biết đơn đã được nhận hay chưa.
export const quoteCounterOrder = (data: CounterQuoteRequest) =>
  request.post<CounterQuote>({ url: route + '/counter-quote', data, silent: true })

export const createCounterOrder = (data: CounterCreateRequest) =>
  request.post<CounterOrder>({ url: route + '/counter-create', data, silent: true, timeout: 15000 })
