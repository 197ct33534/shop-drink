import { getSplitShops } from '@/api/mall/order/storeOrder/splitPayment'
import { checkPermi } from '@/utils/permission'
import { splitAction } from './split.mjs'

type Order = Parameters<typeof splitAction>[0] & { shopId: number }

/** Nút tách tiền của một đơn: tách, chỉ xem các lần đã thu, hoặc không có gì. */
export function useSplitShops() {
  const allowed = checkPermi(['order:store-order:guest-cash'])
  const enabled = shallowRef<ReadonlySet<number>>(new Set())
  onMounted(async () => {
    if (!allowed) return
    try {
      enabled.value = new Set((await getSplitShops()).map(({ id }) => id))
    } catch {
      // Không tải được thì coi như chưa bật. Thu tiền thông thường vẫn dùng được.
    }
  })
  return { splitOf: (order: Order) => (allowed ? splitAction(order, enabled.value.has(order.shopId)) : undefined) }
}
