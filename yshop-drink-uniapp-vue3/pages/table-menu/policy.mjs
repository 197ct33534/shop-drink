// Chính sách của quán: khách phải đồng ý đúng bản đang áp dụng trước khi gửi đơn.

export const policyChangedCode = 1009000111

const sectionTitles = [
  ['paymentTerms', 'Giá và thanh toán'],
  ['refundTerms', 'Hủy đơn và hoàn tiền'],
  ['mutualTerms', 'Quyền và nghĩa vụ'],
  ['complaintTerms', 'Phản ánh và khiếu nại'],
  ['privacyTerms', 'Dữ liệu cá nhân'],
]
const text = value => typeof value === 'string' ? value.trim() : ''

/** Mã bản chính sách, hoặc null khi quán chưa công bố hay máy chủ bản cũ không gửi. */
export function policyId(value) {
  const id = Number(value)
  return Number.isSafeInteger(id) && id > 0 ? id : null
}

/** Nội dung để hiện cho khách, hoặc null khi phản hồi thiếu phần bắt buộc hoặc không đúng bản đã hỏi. */
export function parsePolicy(value, id) {
  const content = value?.content
  if (!content || policyId(value.id) !== id) return null
  const seller = text(content.sellerName)
  const address = text(content.sellerAddress)
  const phone = text(content.phone)
  const sections = sectionTitles.map(([key, title]) => ({ key, title, body: text(content[key]) }))
  if (!seller || !address || !phone || sections.some(section => !section.body)) return null
  const publishedAt = Number(value.publishedAt)
  return {
    id,
    seller,
    address,
    phone,
    phoneLink: 'tel:' + phone.replace(/[^0-9+]/g, ''),
    email: text(content.email),
    registrationNo: text(content.registrationNo),
    platformNotice: text(content.platformNotice),
    sections,
    publishedOn: Number.isSafeInteger(publishedAt) && publishedAt > 0
      ? new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', day: '2-digit', month: '2-digit', year: 'numeric' }).format(publishedAt)
      : '',
  }
}

/** Quán đổi chính sách sau khi khách mở trang. Máy chủ xét sau khi tìm đơn cũ nên chắc chắn chưa có đơn. */
export function policyRejection(failure) {
  return Number(failure?.data?.code) === policyChangedCode
}
