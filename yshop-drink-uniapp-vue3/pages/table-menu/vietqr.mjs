// Mã VietQR riêng cho đơn: nội dung nhận từ máy chủ và lịch tự hỏi xem tiền đã về chưa.
import { vndAmount } from './quote.mjs'

const firstWait = 6_000
const longWait = 20_000
const lifetime = 15 * 60_000
export const receiptTimeout = 10_000

function trustedCheckoutUrl(value) {
  try {
    const url = new URL(value)
    return url.origin === 'https://pay.payos.vn' && !url.username && !url.password ? url.href : ''
  } catch {
    return ''
  }
}

/** Yêu cầu chuyển khoản hợp lệ cho đúng số tiền của đơn, hoặc null. */
export function parseTransfer(data, total, now = Date.now()) {
  const reference = String(data?.orderCode ?? '')
  if (data?.currency !== 'VND' || data.status !== 'PENDING' || vndAmount(data.amount) !== total ||
      !/^\d{1,16}$/.test(reference) || typeof data.simulated !== 'boolean') return null
  if (data.simulated) return { reference, amount: total, simulated: true, qrText: '', checkoutUrl: '', expiresAt: null }
  const qrText = typeof data.qrCode === 'string' && data.qrCode.length > 0 && data.qrCode.length <= 1024 ? data.qrCode : ''
  const checkoutUrl = trustedCheckoutUrl(data.checkoutUrl)
  if (!qrText && !checkoutUrl) return null
  const expiresAt = Number(data.expiresAt)
  return { reference, amount: total, simulated: false, qrText, checkoutUrl,
    expiresAt: Number.isSafeInteger(expiresAt) && expiresAt > now ? expiresAt : null }
}

/** Bao lâu nữa thì hỏi lại trạng thái đơn, hoặc null khi mã đã hết hạn. */
export function nextTransferCheck(transfer, startedAt, now = Date.now()) {
  if (!transfer || transfer.simulated) return null
  const left = (transfer.expiresAt ?? startedAt + lifetime) - now
  if (left <= 0) return null
  // Cả quán dùng chung Wi-Fi nên chung một giới hạn số lần gọi. Hỏi nhanh lúc đầu rồi thưa dần.
  return Math.min(left, now - startedAt < 60_000 ? firstWait : longWait)
}

/** Yêu cầu bị treo khi điện thoại đổi mạng thì coi như lỗi, để lượt sau vẫn được hẹn. */
export function withTimeout(promise, limit = receiptTimeout) {
  let timer
  return Promise.race([promise, new Promise((_, reject) => { timer = setTimeout(() => reject(new Error('timeout')), limit) })])
    .finally(() => clearTimeout(timer))
}

/** Giờ và phút theo giờ Việt Nam. */
export const transferTime = value => new Intl.DateTimeFormat('vi-VN',
  { timeZone: 'Asia/Ho_Chi_Minh', hour: '2-digit', minute: '2-digit' }).format(value)
