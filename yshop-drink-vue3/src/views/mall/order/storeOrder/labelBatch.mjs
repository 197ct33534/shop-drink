// Quy tắc in và xác nhận tem của cả đơn. Tách khỏi màn hình để kiểm thử bằng node --test.
// Máy chủ vẫn giữ trạng thái từng tem theo lần in (attempt). Ở đây chỉ gọi lần lượt và ghi lại tem nào không đổi được.

const STALE = 409
export const PAGE_SIZE = 100

/** @typedef {{ id: number, cupNumber: number, totalCups: number, labelCount?: number, status: string, attempt: number }} Cup */

/**
 * Tải đủ tem của một đơn qua nhiều trang, xếp theo số ly. Đơn không còn tem thì trả về mảng rỗng.
 * Đủ nghĩa là bằng số tem máy chủ báo đơn còn lại, đã trừ ly được hoàn. Thiếu thì báo, không in lặng lẽ.
 * @template {Cup} T
 * @param {(pageNo: number, pageSize: number) => Promise<{ list: T[], total: number }>} fetchPage
 * @returns {Promise<T[]>}
 */
export async function loadOrderCups(fetchPage) {
  /** @type {Map<number, T>} */
  const cups = new Map()
  for (let pageNo = 1; ; pageNo++) {
    const { list, total } = await fetchPage(pageNo, PAGE_SIZE)
    for (const cup of list) cups.set(cup.id, cup)
    if (!list.length || pageNo * PAGE_SIZE >= total) break
  }
  const sorted = [...cups.values()].sort((a, b) => a.cupNumber - b.cupNumber)
  const expected = sorted[0]?.labelCount ?? sorted[0]?.totalCups
  if (sorted.length && sorted.length !== expected) {
    throw new RangeError(`Mới tải được ${sorted.length}/${expected} ly của đơn. Chưa in ly nào, hãy bấm lại.`)
  }
  return sorted
}

/**
 * Đổi trạng thái lần lượt từng tem. Tem người khác vừa đổi (409) thì bỏ qua và làm tiếp.
 * Lỗi khác, ví dụ mất mạng, thì dừng để không giữ lượt của những tem sẽ không in.
 * @template {Cup} T
 * @param {readonly T[]} cups
 * @param {(cup: T) => Promise<Partial<T>>} change
 * @param {() => boolean} [stopped]
 * @returns {Promise<{ done: T[], taken: T[], left: T[], error?: unknown }>}
 */
export async function changeCups(cups, change, stopped = () => false) {
  /** @type {T[]} */ const done = []
  /** @type {T[]} */ const taken = []
  for (const [index, cup] of cups.entries()) {
    if (stopped()) return { done, taken, left: cups.slice(index) }
    try {
      done.push({ ...cup, ...(await change(cup)) })
    } catch (error) {
      if (/** @type {any} */ (error)?.code === STALE) taken.push(cup)
      else return { done, taken, left: cups.slice(index), error }
    }
  }
  return { done, taken, left: [] }
}

/**
 * Các tem được xác nhận cùng lúc. Ưu tiên tem in từ màn hình này, để không xác nhận hộ tem máy khác đang in.
 * Màn hình vừa tải lại thì không còn biết ai in, nên lấy mọi tem đang chờ kết quả.
 * @template {Cup} T
 * @param {readonly T[]} cups
 * @param {ReadonlyMap<number, number>} mine mã tem và lần in đã mở từ màn hình này
 * @returns {{ cups: T[], others: T[], own: boolean }}
 */
export function confirmable(cups, mine) {
  const waiting = cups.filter((cup) => cup.status === 'UNKNOWN')
  const own = waiting.filter((cup) => mine.get(cup.id) === cup.attempt)
  return own.length
    ? { cups: own, others: waiting.filter((cup) => !own.includes(cup)), own: true }
    : { cups: waiting, others: [], own: false }
}

/**
 * Danh sách ly gọn cho thông báo, ví dụ "1–4, 7".
 * @param {readonly { cupNumber: number }[]} cups
 */
export function cupList(cups) {
  /** @type {number[][]} */
  const ranges = []
  for (const number of cups.map((cup) => cup.cupNumber).sort((a, b) => a - b)) {
    const last = ranges.at(-1)
    if (last && number === last[1] + 1) last[1] = number
    else ranges.push([number, number])
  }
  return ranges.map(([from, to]) => (from === to ? `${from}` : `${from}–${to}`)).join(', ')
}
