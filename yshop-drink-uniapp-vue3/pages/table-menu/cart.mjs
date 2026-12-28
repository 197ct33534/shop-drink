import { closedByRejection } from './ordering.mjs'
import { policyRejection } from './policy.mjs'
import { reconcileQuote, vndAmount } from './quote.mjs'

// Giới hạn trùng với backend: tối đa 50 dòng, mỗi dòng 999 ly.
export const maxCartLines = 50
export const maxLineQuantity = 999

const codes = { priceChanged: 1009000101, itemUnavailable: 1009000102, voucherRejected: 1009000103 }
const rejectedStatuses = new Set([400, 403, 404, 409])

export function remainingQuantity(stock, inCart) {
  const available = Number(stock)
  if (!Number.isSafeInteger(available) || available <= 0) return 0
  return Math.max(0, Math.min(available, maxLineQuantity) - inCart)
}

/** Giá trong giỏ theo báo giá mới nhất của quán. */
export function repriceCart(lines, quoteItems) {
  const prices = new Map(quoteItems.map(({ key, unitPrice }) => [key, unitPrice]))
  return lines.map(line => prices.has(line.key) ? { ...line, price: prices.get(line.key) } : line)
}

/**
 * Trả về câu báo cho khách khi quán chắc chắn chưa nhận đơn, hoặc null khi chưa rõ kết quả.
 * Chưa rõ kết quả thì phải giữ yêu cầu cũ để gửi lại mà không tạo hai đơn.
 */
export function orderRejection(failure, uncertainBefore = false) {
  const code = Number(failure?.data?.code)
  const reason = typeof failure?.data?.msg === 'string' ? failure.data.msg.trim() : ''
  if (code === codes.priceChanged) return 'Giá đã thay đổi. Vui lòng xem lại báo giá trước khi gửi đơn.'
  if (code === codes.itemUnavailable) return (reason || 'Có món vừa hết hàng.') + ' Vui lòng sửa giỏ hàng rồi kiểm tra lại đơn.'
  if (code === codes.voucherRejected) return reason || 'Mã giảm giá chưa áp dụng được. Vui lòng xem lại báo giá.'
  // Máy chủ tìm đơn cũ trước khi xét giờ bán, nên câu trả lời này chắc chắn là chưa có đơn, kể cả khi gửi lại.
  const closed = closedByRejection(failure)
  if (closed) return closed.message + ' Đơn của bạn chưa được gửi.'
  if (policyRejection(failure)) return 'Chính sách của quán vừa cập nhật. Vui lòng kiểm tra lại đơn, xem chính sách và đánh dấu đồng ý trước khi gửi.'
  if (!rejectedStatuses.has(code)) return null
  // Quán tạm ngưng hoặc mã QR đổi được kiểm tra trước khi tìm đơn cũ, nên lần gửi trước vẫn có thể đã thành công.
  if (uncertainBefore && (code === 403 || code === 404)) return null
  if (code === 403) return 'Quán đang tạm ngưng nhận đơn qua mã QR. Vui lòng hỏi nhân viên.'
  if (code === 404) return 'Mã QR này không còn dùng được. Vui lòng hỏi nhân viên.'
  return 'Quán chưa nhận đơn. Vui lòng kiểm tra lại giỏ hàng.'
}

export function quoteFailure(failure) {
  const code = Number(failure?.data?.code ?? failure?.status)
  const reason = typeof failure?.data?.msg === 'string' ? failure.data.msg.trim() : ''
  if (code === codes.itemUnavailable) return (reason || 'Có món vừa hết hàng.') + ' Vui lòng sửa giỏ hàng.'
  if (code === codes.voucherRejected) return reason || 'Mã giảm giá chưa áp dụng được.'
  if (code === 429) return 'Bạn thao tác hơi nhanh. Vui lòng thử lại sau ít phút.'
  return null
}

/** Gộp với dữ liệu mà tab khác của cùng máy đã lưu, để không tab nào làm mất biên nhận của tab kia. */
export function mergeStoredOrders(stored, pending, receipts, ownRequestId) {
  const known = new Set(receipts.map(({ orderId }) => orderId))
  const others = (Array.isArray(stored?.receipts) ? stored.receipts : []).filter(entry => entry && !known.has(entry.orderId))
  const foreignPending = stored?.pending && stored.pending.requestId !== ownRequestId
    && ![...receipts, ...others].some(({ requestId }) => requestId === stored.pending.requestId)
  return {
    pending: pending ?? (foreignPending ? stored.pending : null),
    receipts: [...receipts, ...others].sort((left, right) => right.at - left.at),
  }
}

/** Kiểm tra báo giá giao hàng do quán tính. Trả về null khi dữ liệu không khớp giỏ hàng. */
export function reconcileDelivery(quote, shopId, destinationId, requested) {
  const fee = vndAmount(quote?.deliveryFee)
  const minimum = vndAmount(quote?.minimumOrderAmount)
  const total = vndAmount(quote?.total)
  if (quote?.simulated !== true || Number(quote.shopId) !== shopId || quote.destinationId !== destinationId ||
      !Number.isSafeInteger(quote.distanceMeters) || quote.distanceMeters < 0 ||
      fee == null || minimum == null || total == null) return null
  const goods = reconcileQuote({ ...quote, tableId: 0, total: quote.subtotal }, { id: 0, shopId }, requested)
  if (!goods || goods.total + fee !== total) return null
  return { items: goods.items, subtotal: goods.total, deliveryFee: fee, minimum, distanceMeters: quote.distanceMeters, total }
}
