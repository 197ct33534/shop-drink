// Quy tắc hoàn từng món. Tách khỏi màn hình để kiểm thử bằng node --test.
// Dùng cùng cách chia giảm giá với tách tiền. Nếu lệch với máy chủ thì máy chủ từ chối, không ghi số khác với màn hình.
import { partOf } from '../split/split.mjs'

/**
 * @typedef {{ id: number, unitPrice: string, quantity: number, returned: number }} ReturnLine
 * @typedef {{ subtotal: string, discount: string, amount: string, refunded: string, lines: ReturnLine[] }} ReturnSource Phần một khách đã trả, hoặc cả đơn.
 * @typedef {Record<number, number>} Picked Số ly được chọn theo mã dòng.
 */

/** Số ly chưa hoàn, cũng là số ly còn phải pha. @param {{ quantity: number, returned?: number }} line */
export const cupsLeft = (line) => line.quantity - (line.returned ?? 0)

/**
 * Nút hoàn món. VietQR mô phỏng hoàn qua bước đối soát riêng.
 * @param {{ paymentStatus: string, preparationStatus: string, paymentMethod: string, currency: string, items?: { quantity: number, returned?: number }[] }} order
 */
export function canReturnItems(order) {
  // Còn một ly thì phải hủy cả đơn. Danh sách không kèm món thì để hộp thoại báo.
  const cups = order.items ? order.items.reduce((sum, item) => sum + cupsLeft(item), 0) : 2
  return order.paymentStatus === 'PAID' && order.preparationStatus !== 'CANCELED' && order.currency === 'VND' &&
    order.paymentMethod !== 'vietqr_simulated' && cups > 1
}

/** Số tiền hoàn cho các ly được chọn. @param {ReturnSource} source @param {Picked} picked */
export function returnAmount(source, picked) {
  const { subtotal, discount, amount } = partOf({
    subtotal: source.subtotal,
    discount: source.discount,
    remaining: String(BigInt(source.amount) - BigInt(source.refunded)),
    lines: source.lines.map((line) => ({ ...line, paidQuantity: line.returned }))
  }, picked)
  return { subtotal, discount, amount }
}

/** Các dòng gửi lên máy chủ. @param {ReturnSource} source @param {Picked} picked */
export const pickedReturn = (source, picked) =>
  source.lines.filter(({ id }) => picked[id] > 0).map(({ id }) => ({ lineId: id, quantity: picked[id] }))

/** Đã chọn hết ly còn lại của cả đơn, khi đó phải hủy đơn. @param {ReturnSource[]} sources @param {Picked} picked */
export const picksEverything = (sources, picked) =>
  Object.values(picked).reduce((sum, cups) => sum + cups, 0) ===
  sources.reduce((sum, source) => sum + source.lines.reduce((cups, line) => cups + cupsLeft(line), 0), 0)
