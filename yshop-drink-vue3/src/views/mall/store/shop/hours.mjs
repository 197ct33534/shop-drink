// Quy tắc nhập giờ bán và giờ mở lại. Tách khỏi màn hình để kiểm thử bằng node --test.
// Mọi giờ đều là giờ Việt Nam, kể cả khi máy tính bảng đặt múi giờ khác.

export const WEEKDAYS = ['Thứ Hai', 'Thứ Ba', 'Thứ Tư', 'Thứ Năm', 'Thứ Sáu', 'Thứ Bảy', 'Chủ nhật']
export const MAX_WINDOWS = 6
export const MAX_SPECIAL_DAYS = 60

/**
 * @typedef {{ opensAt: string, closesAt: string }} HoursWindow
 * @typedef {{ weekday: number, windows: HoursWindow[] }} WeeklyHours
 * @typedef {{ day: string, note?: string | null, windows: HoursWindow[] }} SpecialHours
 * @typedef {{ weeklyEnabled: boolean, weekly: WeeklyHours[], specialDays: SpecialHours[] }} HoursDraft
 */

const parts = new Intl.DateTimeFormat('en-CA', {
  timeZone: 'Asia/Ho_Chi_Minh', hourCycle: 'h23', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit'
})

/** @param {number} epoch @returns {{ day: string, time: string }} */
export function vietnamTime(epoch) {
  const value = Object.fromEntries(parts.formatToParts(new Date(epoch)).map(({ type, value }) => [type, value]))
  return { day: `${value.year}-${value.month}-${value.day}`, time: `${value.hour}:${value.minute}` }
}

/** "2027-01-04 15:30" theo giờ Việt Nam sang mili giây. @param {string} text @returns {number | undefined} */
export function vietnamEpoch(text) {
  if (!/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$/.test(text || '')) return undefined
  const epoch = Date.parse(text.replace(' ', 'T') + ':00+07:00')
  return Number.isNaN(epoch) ? undefined : epoch
}

/** "15:30" trong hôm nay, "15:30 ngày 05/01" với ngày khác. @param {number} epoch @param {number} now */
export function describeMoment(epoch, now) {
  const { day, time } = vietnamTime(epoch)
  return day === vietnamTime(now).day ? time : `${time} ngày ${day.slice(8)}/${day.slice(5, 7)}`
}

/** Đủ bảy ngày theo thứ tự, để màn hình luôn có chỗ nhập. @param {WeeklyHours[]} weekly @returns {WeeklyHours[]} */
export function fullWeek(weekly) {
  return WEEKDAYS.map((_, index) => ({
    weekday: index + 1,
    windows: (weekly.find(({ weekday }) => weekday === index + 1)?.windows ?? []).map((window) => ({ ...window }))
  }))
}

/** Khung mới nối tiếp khung cuối, hoặc 07:00 tới 22:00 cho ngày chưa có khung. @param {HoursWindow[]} windows @returns {HoursWindow} */
export function nextWindow(windows) {
  const last = windows[windows.length - 1]
  return last && last.closesAt > last.opensAt && last.closesAt < '22:00'
    ? { opensAt: last.closesAt, closesAt: '22:00' }
    : { opensAt: '07:00', closesAt: '22:00' }
}

/** @param {HoursWindow} window */
export function closesNextDay({ opensAt, closesAt }) {
  return !!opensAt && !!closesAt && closesAt <= opensAt
}

/** Chỗ còn thiếu trước khi gửi máy chủ, hoặc rỗng. Máy chủ kiểm tra phần còn lại. @param {HoursDraft} draft */
export function missingField(draft) {
  const blank = (windows) => windows.some(({ opensAt, closesAt }) => !opensAt || !closesAt)
  const weekday = draft.weekly.find(({ windows }) => blank(windows))
  if (weekday) return `${WEEKDAYS[weekday.weekday - 1]} còn thiếu giờ mở hoặc giờ đóng.`
  if (draft.specialDays.some(({ day }) => !day)) return 'Có ngày nghỉ hoặc giờ riêng chưa chọn ngày.'
  if (draft.specialDays.some(({ windows }) => blank(windows))) return 'Có ngày riêng còn thiếu giờ mở hoặc giờ đóng.'
  return ''
}

/** Dữ liệu gửi đi, đã bỏ khoảng trắng và ngày không có khung giờ trong tuần. @param {HoursDraft} draft @returns {HoursDraft} */
export function draftRequest(draft) {
  const copy = (windows) => windows.map(({ opensAt, closesAt }) => ({ opensAt, closesAt }))
  return {
    weeklyEnabled: draft.weeklyEnabled,
    weekly: draft.weekly.filter(({ windows }) => windows.length).map(({ weekday, windows }) => ({ weekday, windows: copy(windows) })),
    specialDays: draft.specialDays.map(({ day, note, windows }) => {
      const text = (note ?? '').trim()
      return { day, ...(text ? { note: text } : {}), windows: copy(windows) }
    })
  }
}
