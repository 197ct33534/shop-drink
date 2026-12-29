import { policyId } from './policy.mjs'
import { vndAmount } from './quote.mjs'

const receiptRetention = 7 * 24 * 60 * 60 * 1000
const maxReceipts = 10
const maxReceiptLinks = 20
const requestIdPattern = /^[a-f0-9]{32}$/
const orderIdPattern = /^[a-f0-9]{32}$/

export const guestOrderingEnabled = import.meta.env.VITE_GUEST_TABLE_ORDERS_ENABLED === 'true'

const preparationLabels = {
  PENDING: 'Quầy đã nhận đơn',
  PREPARING: 'Đang pha chế',
  READY: 'Món đã sẵn sàng',
  COMPLETED: 'Đã giao món',
  CANCELED: 'Đã hủy',
}

const paymentLabels = {
  UNPAID: 'Chưa thanh toán',
  PARTIALLY_PAID: 'Đã thanh toán một phần',
  PAID: 'Đã thanh toán',
  REFUNDED: 'Đã hoàn tiền',
  REFUND_REVIEW: 'Đang kiểm tra hoàn tiền',
}

// Object.hasOwn chưa có trên iOS dưới 15.4 và WebView Android dưới 93.
const hasLabel = (labels, key) => Object.prototype.hasOwnProperty.call(labels, key)

export function newOrderRequestId() {
  return Array.from(globalThis.crypto.getRandomValues(new Uint8Array(16)),
    byte => byte.toString(16).padStart(2, '0')).join('')
}

export function hasReceiptIdentity(value) {
  return typeof value?.orderId === 'string' && orderIdPattern.test(value.orderId)
    && Number.isSafeInteger(value.numberId) && value.numberId > 0
    && value.currency === 'VND' && vndAmount(value.total) != null
}

function receiptLines(items) {
  if (!Array.isArray(items)) return []
  const lines = items.map((line, index) => ({
    key: String(index),
    name: line?.name,
    quantity: line?.quantity,
    options: Array.isArray(line?.options) ? line.options : [],
    lineTotal: vndAmount(line?.lineTotal),
    ...(line?.note ? { note: line.note } : {}),
    ...(line?.returned > 0 ? { returned: line.returned } : {}),
  }))
  return lines.every(line => typeof line.name === 'string' && line.lineTotal != null && line.quantity > 0) ? lines : []
}

export function parseReceipt(value, orderId) {
  if (!hasReceiptIdentity(value) || value.orderId !== orderId ||
      !hasLabel(preparationLabels, value.preparationStatus) ||
      !hasLabel(paymentLabels, value.paymentStatus) ||
      typeof value.tableLabel !== 'string' || !value.tableLabel.trim()) return null
  const discount = vndAmount(value.discount ?? 0)
  const subtotal = vndAmount(value.subtotal ?? value.total)
  if (discount == null || subtotal == null || subtotal - discount !== vndAmount(value.total)) return null
  // Quầy đang thu từng phần. Không cho trả cả đơn bằng VietQR nữa, chỉ báo số còn lại để khách trả tại quầy.
  const remaining = value.paymentStatus === 'PARTIALLY_PAID' ? vndAmount(value.remaining) : null
  // Quán đã trả lại tiền một số món. Đơn vẫn còn hiệu lực với các món còn lại.
  const refunded = vndAmount(value.refunded ?? 0)
  return {
    numberId: value.numberId,
    tableLabel: value.tableLabel,
    items: receiptLines(value.items),
    total: value.total,
    ...(discount ? { discount, subtotal } : {}),
    ...(remaining ? { remaining } : {}),
    ...(refunded ? { refunded } : {}),
    policyId: policyId(value.policyId),
    // Máy chủ quyết định theo từng chi nhánh. Bản mô phỏng còn cần cờ build, vì không có tiền thật.
    transferQr: value.transferQr === 'payos' || value.transferQr === 'simulated' ? value.transferQr : null,
    canPay: value.paymentStatus === 'UNPAID' && value.preparationStatus !== 'CANCELED',
    preparationStatus: value.preparationStatus,
    preparation: preparationLabels[value.preparationStatus],
    payment: refunded && value.paymentStatus === 'PAID' ? 'Đã hoàn một phần' : paymentLabels[value.paymentStatus],
  }
}

export function compactReceipts(entries, now = Date.now()) {
  return (Array.isArray(entries) ? entries : [])
    .filter(entry => entry && typeof entry.requestId === 'string' && requestIdPattern.test(entry.requestId)
      && typeof entry.orderId === 'string' && orderIdPattern.test(entry.orderId)
      && Number.isSafeInteger(entry.numberId) && entry.numberId > 0
      && Number.isFinite(entry.at) && now >= entry.at && now - entry.at < receiptRetention)
    .slice(0, maxReceipts)
}

export async function qrReceiptDigest(token) {
  if (!globalThis.crypto?.subtle) return null
  const hash = await globalThis.crypto.subtle.digest('SHA-256', new TextEncoder().encode(token))
  return Array.from(new Uint8Array(hash), byte => byte.toString(16).padStart(2, '0')).join('')
}

export function compactReceiptLinks(entries, now = Date.now()) {
  return (Array.isArray(entries) ? entries : [])
    .filter(entry => entry && typeof entry.digest === 'string' && /^[a-f0-9]{64}$/.test(entry.digest)
      && typeof entry.key === 'string' && /^yshop:guest-orders:[1-9][0-9]*:[1-9][0-9]*$/.test(entry.key)
      && Number.isFinite(entry.at) && now >= entry.at && now - entry.at < receiptRetention)
    .slice(0, maxReceiptLinks)
}
