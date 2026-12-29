// Quy tắc của sơ đồ bàn. Tách khỏi màn hình để kiểm thử bằng node --test.

/** Hộp thoại thu tiền nhận tối đa 9 chữ số. */
const MAX_AMOUNT = 999_999_999

/** Chữ và màu của từng trạng thái. Bàn trống không có màu. */
export const tableStates = /** @type {const} */ ({
  EMPTY: { label: 'Trống', tone: undefined },
  SERVING: { label: 'Đang phục vụ', tone: 'preparing' },
  UNPAID: { label: 'Còn tiền chưa thu', tone: 'pending' },
  AWAITING_CLEAR: { label: 'Chờ dọn bàn', tone: 'done' }
})

/**
 * "Bàn 2" đứng trước "Bàn 10".
 * @template {{ label: string }} T @param {T[]} tables @returns {T[]}
 */
export const sortTables = (tables) =>
  [...tables].sort((a, b) => a.label.localeCompare(b.label, 'vi', { numeric: true }))

/**
 * Thời gian khách đã ngồi, tính từ đơn đầu tiên.
 * @param {string | number | Date | null | undefined} since @param {number} now
 */
export function seatedTime(since, now) {
  const from = since ? new Date(since).getTime() : NaN
  const minutes = Math.max(0, Math.floor((now - from) / 60_000))
  if (!Number.isFinite(minutes)) return ''
  if (minutes < 1) return 'Vừa ngồi'
  if (minutes < 60) return `${minutes} phút`
  const hours = Math.floor(minutes / 60)
  if (hours >= 24) return `${Math.floor(hours / 24)} ngày`
  return minutes % 60 ? `${hours} giờ ${minutes % 60} phút` : `${hours} giờ`
}

/** @param {{ paymentStatus: string, preparationStatus: string }} order */
export const isUnpaid = (order) =>
  (order.paymentStatus === 'UNPAID' || order.paymentStatus === 'PARTIALLY_PAID') && order.preparationStatus !== 'CANCELED'

/**
 * Các đơn còn phải thu trong số đơn được chọn, kèm tổng còn lại. Không chọn đơn nào thì lấy cả bàn, trừ đơn tồn từ ngày
 * trước (`old`), để khách hôm nay không bị thu nhầm tiền của khách khác.
 * `total` trống khi không có gì để thu.
 * @template {{ id: number, total: string, remaining?: string, paymentStatus: string, preparationStatus: string }} T
 * @param {T[]} orders @param {ReadonlySet<number>} [selected] @param {number[]} [old]
 */
export function collectable(orders, selected = new Set(), old = []) {
  const unpaid = orders.filter((order) => isUnpaid(order) && (selected.size ? selected.has(order.id) : !old.includes(order.id)))
  const total = unpaid.reduce((sum, order) => sum + Number(order.remaining ?? order.total), 0)
  const valid = unpaid.length > 0 && Number.isSafeInteger(total) && total <= MAX_AMOUNT
  return { orders: unpaid, total: valid ? String(total) : undefined }
}

/**
 * Các đơn trên phiếu gộp: đơn được chọn, hoặc cả bàn trừ đơn tồn từ ngày trước. Dưới hai đơn thì dùng phiếu của đơn.
 * @param {{ id: number }[]} orders @param {ReadonlySet<number>} [selected] @param {number[]} [old]
 */
export function slipOrders(orders, selected = new Set(), old = []) {
  const ids = orders.map(({ id }) => id).filter((id) => (selected.size ? selected.has(id) : !old.includes(id)))
  return ids.length > 1 ? ids : []
}

/**
 * Giữ nguyên mã yêu cầu khi gửi lại đúng nội dung cũ, để máy chủ trả kết quả của lần đầu thay vì làm hai lần.
 * @param {() => string} newId
 */
export function requestIds(newId) {
  let last = ''
  let id = ''
  return {
    /** @param {unknown} body */
    for(body) {
      const key = JSON.stringify(body)
      if (key !== last) {
        last = key
        id = newId()
      }
      return id
    },
    /** Gọi khi đã có kết quả, để lần thao tác sau dùng mã mới. */
    done() {
      last = ''
    }
  }
}
