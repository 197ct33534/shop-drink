// Quy tắc xử lý khoản VietQR không khớp. Máy chủ tính lại và từ chối nếu khác.

/** Lý do chưa khớp, và cách xử lý đã chọn. */
export const REASONS = {
  AMOUNT_SHORT: 'Chuyển thiếu',
  AMOUNT_OVER: 'Chuyển thừa',
  AMOUNT_MISMATCH: 'Sai số tiền',
  LINK_MISMATCH: 'Sai mã yêu cầu thanh toán',
  RECEIVER_MISMATCH: 'Sai tài khoản nhận',
  CURRENCY_MISMATCH: 'Sai đơn vị tiền',
  ORDER_NOT_FOUND: 'Không tìm thấy đơn',
  ORDER_CLOSED: 'Đơn đã hủy',
  ALREADY_PAID: 'Đơn đã thu trước đó',
  PARTIALLY_PAID: 'Quầy đã thu một phần của đơn',
  EXPIRED: 'Yêu cầu thanh toán đã hết hạn',
  MATCHED: 'Khớp đơn'
}

/**
 * Chia khoản nhận được: phần có chỗ nhận (số đơn còn phải thu, hoặc số đã ghi tay), và phần dư phải trả lại khách.
 * @param {string} amount @param {string | null | undefined} due
 */
export function allocate(amount, due) {
  const received = Number(amount)
  const owed = Number(due ?? 0)
  const applied = Math.min(received, owed)
  return { applied: String(applied), excess: String(received - applied), remaining: String(owed - applied) }
}

/**
 * Cách xử lý hợp nhất với tình trạng của đơn, để chọn sẵn. Người dùng vẫn đổi được. Đơn có khoản ghi tay thì không chọn sẵn:
 * đó có thể là cùng một khoản, cũng có thể khách đã chuyển hai lần, chỉ người xem ứng dụng ngân hàng mới biết.
 * @param {{ due: string | null, recordedByHand: string | null }} entry
 * @returns {'APPLY' | 'RETURNED' | undefined}
 */
export function suggestedAction(entry) {
  if (entry.recordedByHand) return undefined
  return Number(entry.due ?? 0) > 0 ? 'APPLY' : 'RETURNED'
}

const ways = /** @type {const} */ ({ cash: 'tiền mặt', bank_transfer: 'chuyển khoản' })

/**
 * Câu tóm tắt cách đã xử lý.
 * @param {{ action: string, orderNumber: number | null, applied: string, returned: string, returnMethod: 'cash' | 'bank_transfer' | null }} handled
 * @param {(amount: string) => string} money
 */
export function describeHandled(handled, money) {
  const returned = handled.returnMethod ? `trả lại khách ${money(handled.returned)} bằng ${ways[handled.returnMethod]}` : ''
  switch (handled.action) {
    case 'APPLY':
      return `Tính ${money(handled.applied)} vào đơn #${handled.orderNumber ?? '?'}` + (returned && `, ${returned}`)
    case 'RECORDED':
      return `Là ${money(handled.applied)} đã ghi tay ở đơn #${handled.orderNumber ?? '?'}` + (returned && `, ${returned}`)
    case 'RETURNED':
      return 'Đã ' + returned
    default:
      return 'Chỉ ghi chú, tiền chưa có chỗ trong sổ'
  }
}
