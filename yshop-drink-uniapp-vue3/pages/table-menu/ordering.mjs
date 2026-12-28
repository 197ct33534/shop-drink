// Quán có đang nhận đơn của khách không. Máy chủ tính theo giờ Việt Nam và soạn sẵn câu báo, trang chỉ hiển thị,
// nên đồng hồ hay múi giờ trên điện thoại của khách không ảnh hưởng.

export const notAcceptingCode = 1009000110

const fallbackMessage = 'Quán đang tạm ngưng nhận đơn. Vui lòng hỏi nhân viên.'
const minCheckDelay = 5_000
const maxCheckDelay = 60_000

function messageOf(value) {
  return typeof value === 'string' && value.trim() ? value.trim() : fallbackMessage
}

/**
 * Trả về { message, reopensAt } khi quán không nhận đơn, hoặc null khi đang nhận.
 * Máy chủ bản cũ không gửi trạng thái thì coi như đang nhận, máy chủ vẫn là nơi quyết định khi gửi đơn.
 */
export function closedNotice(ordering) {
  if (!ordering || typeof ordering.state !== 'string' || ordering.state === 'OPEN') return null
  const reopensAt = Number(ordering.reopensAt)
  return {
    message: messageOf(ordering.message),
    reopensAt: Number.isSafeInteger(reopensAt) && reopensAt > 0 ? reopensAt : null,
  }
}

/** Đơn vừa bị từ chối vì quán không nhận đơn, hoặc null nếu bị từ chối vì lý do khác. */
export function closedByRejection(failure) {
  return Number(failure?.data?.code) === notAcceptingCode
    ? { message: messageOf(failure.data.msg), reopensAt: null } : null
}

/** Bao lâu nữa thì hỏi lại máy chủ. Nhân viên có thể mở lại sớm hơn giờ hẹn nên không chờ quá một phút. */
export function nextCheckDelay(notice, now = Date.now()) {
  if (!notice.reopensAt) return maxCheckDelay
  return Math.min(maxCheckDelay, Math.max(minCheckDelay, notice.reopensAt - now + 1_000))
}
