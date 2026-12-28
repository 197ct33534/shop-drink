import type { CounterCreateRequest, ServiceMode } from '@/api/mall/order/storeOrder/counter'
import { useUserStoreWithOut } from '@/store/modules/user'
import { newRequestId, type CartLine } from './cart.mjs'

interface CounterCart {
  lines: CartLine[]
  serviceMode: ServiceMode
  tableId?: number
  /** Giữ nguyên tới khi có mã đơn hoặc bỏ giỏ, để gửi lại bao nhiêu lần cũng chỉ ra một đơn. */
  requestId: string
  /** Yêu cầu đã gửi mà chưa biết kết quả. Có giá trị thì giỏ bị khóa. */
  pending?: CounterCreateRequest
}

const emptyCart = (serviceMode: ServiceMode = 'PICKUP'): CounterCart => ({ lines: [], serviceMode, requestId: newRequestId() })

/** Giỏ hàng lưu theo tab trình duyệt, nhân viên và chi nhánh, còn nguyên khi tải lại trang hoặc chuyển sang màn khác. */
export function useCounterCart(shopId: Ref<number | undefined>) {
  const userId = useUserStoreWithOut().getUser.id
  const cart = ref<CounterCart>(emptyCart())
  const key = () => `shop-drink:counter-cart:${userId}:${shopId.value}`

  watch(shopId, () => {
    let saved: CounterCart | undefined
    try {
      saved = JSON.parse(sessionStorage.getItem(key()) ?? 'null') ?? undefined
    } catch {
      // Dữ liệu hỏng thì bắt đầu giỏ mới.
    }
    cart.value = saved && Array.isArray(saved.lines) && saved.requestId ? saved : emptyCart()
  }, { immediate: true, flush: 'sync' })

  // Ghi ngay khi đổi, để yêu cầu đang gửi không mất nếu trình duyệt đóng giữa chừng.
  watch(cart, (value) => {
    if (shopId.value !== undefined) sessionStorage.setItem(key(), JSON.stringify(value))
  }, { deep: true, flush: 'sync' })

  const reset = () => {
    cart.value = emptyCart(cart.value.serviceMode)
  }
  return { cart, reset }
}
