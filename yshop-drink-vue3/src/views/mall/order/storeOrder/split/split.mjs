// Quy tắc tách tiền. Tách khỏi màn hình để kiểm thử bằng node --test.
// Phải cho cùng kết quả với SplitAllocation ở máy chủ. Nếu lệch, máy chủ từ chối lần thu chứ không ghi số khác với màn hình.
import { isUnpaid } from '../tables/tableMap.mjs'

/**
 * @typedef {{ id: number, unitPrice: string, quantity: number, paidQuantity: number }} SplitLine
 * @typedef {{ subtotal: string, discount: string, remaining: string, lines: SplitLine[] }} SplitOrder
 * @typedef {Record<number, number>} Picked Số ly được chọn theo mã dòng.
 */

/** @param {SplitLine} line */
export const unpaidCups = (line) => line.quantity - line.paidQuantity

/**
 * Nút tách tiền của một đơn. Đơn một ly thì không có gì để tách. Danh sách không kèm món thì để người dùng tự mở xem.
 * @param {{ paymentStatus: string, preparationStatus: string, collected?: string, items?: { quantity: number }[] }} order
 * @param {boolean} enabled Chi nhánh đã bật tách tiền.
 * @returns {'split' | 'view' | undefined}
 */
export function splitAction(order, enabled) {
  const cups = order.items ? order.items.reduce((sum, { quantity }) => sum + quantity, 0) : 2
  if (enabled && isUnpaid(order) && cups > 1) return 'split'
  return order.collected === undefined ? undefined : 'view'
}

/**
 * Số tiền của phần được chọn. Giảm giá tính lũy kế trên phần món đã trả, nên lần thu cuối nhận nốt phần làm tròn.
 * Dùng BigInt vì tích của giảm giá và tiền món vượt giới hạn số nguyên của JavaScript.
 * @param {SplitOrder} order @param {Picked} picked
 */
export function partOf(order, picked) {
  const two = BigInt(2)
  const gross = BigInt(order.subtotal)
  const discount = BigInt(order.discount)
  /** @param {(line: SplitLine) => number} cups */
  const total = (cups) => order.lines.reduce((sum, line) => sum + BigInt(line.unitPrice) * BigInt(cups(line)), BigInt(0))
  /** @param {bigint} items */
  const discountUpTo = (items) => (gross ? (two * discount * items + gross) / (two * gross) : BigInt(0))
  const before = total((line) => line.paidQuantity)
  const items = total((line) => picked[line.id] ?? 0)
  const share = discountUpTo(before + items) - discountUpTo(before)
  const amount = items - share
  return {
    subtotal: String(items),
    discount: String(share),
    amount: String(amount),
    /** Còn phải thu sau khi thu phần này. */
    remaining: String(BigInt(order.remaining) - amount)
  }
}

/** Các dòng gửi lên máy chủ. @param {SplitOrder} order @param {Picked} picked */
export const pickedLines = (order, picked) =>
  order.lines.filter(({ id }) => picked[id] > 0).map(({ id }) => ({ lineId: id, quantity: picked[id] }))
