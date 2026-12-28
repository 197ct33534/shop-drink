import request from '@/config/axios'

export interface ShopPolicyContent {
  sellerName: string
  sellerAddress: string
  /** Mã số thuế hoặc số đăng ký kinh doanh. */
  registrationNo: string | null
  phone: string
  email: string | null
  /** Mã hoặc ngày thông báo nền tảng đặt hàng với cơ quan quản lý. */
  platformNotice: string | null
  paymentTerms: string
  refundTerms: string
  mutualTerms: string
  complaintTerms: string
  privacyTerms: string
}

export interface ShopPolicy {
  id: number
  revision: number
  content: ShopPolicyContent
  publishedAt: number
  publishedBy: string | null
}

export interface ShopPolicyConfig {
  shopId: number
  /** Trống khi chi nhánh chưa công bố. */
  current: ShopPolicy | null
  shopName: string
  shopAddress: string
  shopPhone: string
}

const route = '/store/policy'

export const getShopPolicy = (shopId: number) =>
  request.get<ShopPolicyConfig>({ url: route + '/config', params: { shopId } })

/** `revision` là bản đang thấy, 0 khi chưa công bố lần nào. */
export const publishShopPolicy = (shopId: number, revision: number, content: ShopPolicyContent) =>
  request.post<ShopPolicy>({ url: route + '/publish', data: { shopId, revision, ...content } })
