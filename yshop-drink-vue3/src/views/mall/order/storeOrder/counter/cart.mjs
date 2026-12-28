// Quy tắc của giỏ hàng tại quầy. Tách khỏi màn hình để kiểm thử bằng node --test.

// Giới hạn trùng với backend: tối đa 50 dòng, mỗi dòng 999 ly, tổng tối đa 999.999.999 đồng.
export const MAX_LINES = 50
export const MAX_QUANTITY = 999
export const MAX_NOTE = 120

const CODES = { priceChanged: 1009000101, itemUnavailable: 1009000102, busy: 1009000104, shopClosed: 1009000105 }

/**
 * @typedef {{ productId: number, sku: string, name: string, options: string[], choices: string[], price: number, quantity: number, note: string }} CartLine
 * @typedef {{ groups: { name: string, values: string[] }[], variants: { sku: string, price: string, stock: number }[] }} MenuItem
 */

const parts = (sku) => (sku ? sku.split(',') : [])

/** Các lựa chọn có nằm trong SKU không. SKU sắp nhãn theo thứ tự riêng nên so theo tập có lặp. */
function includesAll(sku, choices) {
  const rest = parts(sku)
  return choices.every((choice) => {
    const at = rest.indexOf(choice)
    if (at < 0) return false
    rest.splice(at, 1)
    return true
  })
}

/**
 * Dòng giá ứng với lựa chọn đã đủ, hoặc undefined.
 * @param {MenuItem} item @param {string[]} choices
 */
export function findVariant(item, choices) {
  if (choices.length !== item.groups.length || choices.some((choice) => !choice)) return undefined
  const matches = item.variants.filter(({ sku }) => parts(sku).length === choices.length && includesAll(sku, choices))
  return matches.length === 1 ? matches[0] : undefined
}

/**
 * Giá trị này còn bán được với các nhóm đã chọn khác không.
 * @param {MenuItem} item @param {string[]} choices @param {number} index @param {string} value
 */
export function isChoiceAvailable(item, choices, index, value) {
  const wanted = item.groups.map((_, group) => (group === index ? value : choices[group])).filter(Boolean)
  return item.variants.some(({ sku, stock }) => stock > 0 && includesAll(sku, wanted))
}

/** Nhóm chỉ có một giá trị thì chọn sẵn. @param {MenuItem} item @returns {string[]} */
export const initialChoices = (item) => item.groups.map(({ values }) => (values.length === 1 ? values[0] : ''))

/** "50%" đứng một mình không rõ nghĩa, nên thêm tên nhóm giống như trên tem. @param {MenuItem} item @param {string[]} choices */
export const describeChoices = (item, choices) =>
  choices.map((choice, index) =>
    /^\d+([.,]\d+)?\s*%?$/.test(choice.trim()) ? `${choice.trim()} ${item.groups[index].name.trim().toLowerCase()}` : choice)

/** @param {CartLine} line */
export const lineKey = ({ productId, sku, note }) => JSON.stringify([productId, sku, note])

/** @param {CartLine[]} lines */
export const cartTotal = (lines) => lines.reduce((sum, { price, quantity }) => sum + price * quantity, 0)
/** @param {CartLine[]} lines */
export const cupCount = (lines) => lines.reduce((sum, { quantity }) => sum + quantity, 0)

/**
 * Số ly của cùng món và tùy chọn đang nằm ở các dòng khác, vì chúng lấy chung một tồn kho.
 * @param {CartLine[]} lines @param {number} productId @param {string} sku @param {string} [exceptKey]
 */
export const quantityElsewhere = (lines, productId, sku, exceptKey) =>
  cupCount(lines.filter((line) => line.productId === productId && line.sku === sku && lineKey(line) !== exceptKey))

/**
 * Thêm hoặc sửa một dòng. Cùng món, tùy chọn và ghi chú thì gộp số ly, khác ghi chú thì giữ hai dòng.
 * @param {CartLine[]} lines @param {CartLine} line @param {string} [replacedKey] dòng đang sửa
 * @returns {CartLine[]}
 */
export function putLine(lines, line, replacedKey) {
  const next = { ...line, note: line.note.trim() }
  const key = lineKey(next)
  const twin = lines.find((other) => lineKey(other) === key && key !== replacedKey)
  if (twin) {
    return lines.filter((other) => lineKey(other) !== replacedKey || other === twin)
      .map((other) => (other === twin ? { ...next, quantity: Math.min(MAX_QUANTITY, twin.quantity + next.quantity) } : other))
  }
  return lines.some((other) => lineKey(other) === replacedKey)
    ? lines.map((other) => (lineKey(other) === replacedKey ? next : other))
    : [...lines, next]
}

/** @param {CartLine[]} lines */
export const orderItems = (lines) =>
  lines.map(({ productId, sku, quantity, note }) => ({ productId, sku, quantity, ...(note ? { note } : {}) }))

/**
 * Áp giá mới của máy chủ vào giỏ. Trả về null khi báo giá không khớp giỏ hàng.
 * @param {CartLine[]} lines
 * @param {{ items: { productId: number, sku: string, quantity: number, unitPrice: string }[], total: string }} quote
 */
export function applyQuote(lines, quote) {
  if (quote.items.length !== lines.length) return null
  const priced = lines.map((line, index) => {
    const item = quote.items[index]
    const price = Number(item.unitPrice)
    return item.productId === line.productId && item.sku === line.sku && item.quantity === line.quantity && Number.isSafeInteger(price)
      ? { ...line, price } : null
  })
  if (priced.some((line) => !line)) return null
  const result = /** @type {CartLine[]} */ (priced)
  return String(cartTotal(result)) === quote.total ? result : null
}

/**
 * Lỗi khi gửi đơn có nghĩa gì:
 * - unknown: chưa rõ đơn đã được nhận chưa. Giữ nguyên giỏ và mã yêu cầu, chỉ được gửi lại đúng yêu cầu đó.
 * - price: giá đã đổi, chưa tạo đơn.
 * - conflict: mã này đã tạo một đơn có nội dung khác.
 * - rejected: máy chủ chắc chắn chưa nhận đơn, cho sửa giỏ.
 * @param {unknown} error @param {boolean} [uncertainBefore] lần gửi trước chưa rõ kết quả
 * @returns {'unknown' | 'price' | 'conflict' | 'rejected'}
 */
export function sendOutcome(error, uncertainBefore = false) {
  const code = /** @type {any} */ (error)?.code
  if (code === CODES.priceChanged) return 'price'
  if (code === 409) return 'conflict'
  if ([400, 404, CODES.itemUnavailable, CODES.shopClosed].includes(code)) return 'rejected'
  // Quyền và chi nhánh được kiểm tra trước khi tìm đơn cũ, nên lần gửi trước vẫn có thể đã thành công.
  if (code === 403) return uncertainBefore ? 'unknown' : 'rejected'
  return 'unknown'
}

/** Mã yêu cầu 128 bit. Không dùng crypto.randomUUID vì trang mở qua HTTP trong mạng nội bộ không có hàm này. */
export const newRequestId = () =>
  Array.from(crypto.getRandomValues(new Uint8Array(16)), (byte) => byte.toString(16).padStart(2, '0')).join('')
