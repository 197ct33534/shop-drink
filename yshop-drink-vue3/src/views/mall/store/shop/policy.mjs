// Mẫu chính sách soạn sẵn theo đúng cách phần mềm đang chạy. Chủ quán đọc, sửa và điền các chỗ [điền ...] trước khi công bố.
// Đổi cách lưu dữ liệu hoặc cách thu, hoàn tiền trong phần mềm thì phải sửa mẫu này.

export const TERMS = /** @type {const} */ ([
  { key: 'paymentTerms', label: 'Giá và thanh toán' },
  { key: 'refundTerms', label: 'Hủy đơn và hoàn tiền' },
  { key: 'mutualTerms', label: 'Quyền và nghĩa vụ' },
  { key: 'complaintTerms', label: 'Phản ánh và khiếu nại' },
  { key: 'privacyTerms', label: 'Dữ liệu cá nhân' }
])

const lines = (/** @type {string[]} */ ...items) => items.map((item) => '- ' + item).join('\n')

const template = {
  paymentTerms: lines(
    'Giá trên thực đơn tính bằng đồng Việt Nam và [điền: đã gồm hoặc chưa gồm] thuế giá trị gia tăng.',
    'Tổng tiền phải trả hiện ở bước Kiểm tra đơn, trước khi khách gửi đơn. Quán không thu thêm khoản nào ngoài số này.',
    'Khách thanh toán tại quầy bằng tiền mặt hoặc chuyển khoản vào tài khoản của quán.',
    'Quán nhận đơn trong giờ bán và phục vụ tại bàn khách đã quét mã.',
    'Món hiện theo thứ tự quán sắp xếp. Không món nào trả tiền để được ưu tiên.'
  ),
  refundTerms: lines(
    'Muốn hủy hoặc đổi món, khách báo nhân viên trước khi quán bắt đầu pha. Đơn đã thanh toán được hoàn đủ tiền.',
    'Món làm sai hoặc không đạt, khách báo ngay để quán làm lại món, hoặc hủy đơn và hoàn tiền.',
    'Quán hết món sau khi đã nhận đơn thì báo khách đổi món, hoặc hủy đơn và hoàn tiền.',
    'Tiền hoàn được trả tại quầy hoặc chuyển khoản trong [điền số] ngày làm việc.'
  ),
  mutualTerms: lines(
    'Khách được xem giá, sửa món và kiểm tra tổng tiền trước khi gửi đơn, nhận đúng món đã đặt và yêu cầu hóa đơn.',
    'Khách nhập đúng yêu cầu về món và thanh toán đủ các đơn quán đã nhận.',
    'Quán phục vụ đúng món, đúng giá đã hiện, bảo đảm an toàn thực phẩm và giải quyết phản ánh của khách.',
    'Quán có thể chưa nhận đơn khi hết món, ngoài giờ bán hoặc đang tạm ngừng, và báo lý do ngay trên trang.'
  ),
  complaintTerms: lines(
    'Khách báo ngay tại quầy, hoặc liên hệ số điện thoại, email của quán ở trên, kèm mã đơn và ngày đặt.',
    'Quán xác nhận trong 02 ngày làm việc và trả lời kết quả trong [điền số] ngày.',
    'Nếu chưa thống nhất, hai bên thương lượng, hòa giải, hoặc đưa ra cơ quan có thẩm quyền theo pháp luật.'
  ),
  privacyTerms: lines(
    'Đặt món tại bàn không cần tên, số điện thoại hay tài khoản.',
    'Quán lưu theo đơn: bàn, món, ghi chú khách nhập, thời gian, số tiền và cách thanh toán. Khách không nên ghi thông tin sức khỏe hoặc thông tin riêng vào ô ghi chú.',
    'Mục đích là pha chế, phục vụ, thu tiền, giải quyết khiếu nại và làm sổ sách.',
    'Địa chỉ mạng và loại thiết bị chỉ được lưu khi hệ thống gặp lỗi, để tìm nguyên nhân, và tự xóa sau 30 ngày.',
    'Điện thoại của khách giữ mã các đơn gần đây trong 7 ngày để xem lại trạng thái. Khách xóa được bằng cách xóa dữ liệu trình duyệt.',
    'Đơn và sổ thu được giữ ít nhất 03 năm kể từ ngày đặt.',
    'Người xem được là nhân viên quán giao quyền và [điền: đơn vị cung cấp phần mềm, số điện thoại] khi hỗ trợ kỹ thuật. Quán không bán dữ liệu của khách.',
    'Khách yêu cầu xem, sửa, xóa dữ liệu hoặc khiếu nại qua liên hệ ở trên, kèm mã đơn. Quán phản hồi trong 02 ngày làm việc, cho xem hoặc sửa trong 10 ngày và xóa trong 20 ngày, trừ phần pháp luật buộc phải lưu.'
  )
}

/**
 * Bản đang áp dụng, hoặc mẫu điền sẵn tên, địa chỉ và số điện thoại của chi nhánh khi chưa công bố.
 * @param {import('@/api/mall/store/shop/policy').ShopPolicyConfig} config
 * @returns {import('@/api/mall/store/shop/policy').ShopPolicyContent}
 */
export function draftPolicy(config) {
  return config.current
    ? { ...config.current.content }
    : {
        sellerName: config.shopName,
        sellerAddress: config.shopAddress,
        registrationNo: '',
        phone: config.shopPhone,
        email: '',
        platformNotice: '',
        ...template
      }
}

const required = [
  ['sellerName', 'tên người bán'],
  ['sellerAddress', 'địa chỉ'],
  ['phone', 'số điện thoại'],
  ...TERMS.map(({ key, label }) => [key, 'phần ' + label])
]

/**
 * Câu nhắc phần còn thiếu, hoặc chuỗi trống khi công bố được.
 * @param {Record<string, any>} draft
 */
export function missingPolicyPart(draft) {
  for (const [key, label] of required) if (!String(draft[key] ?? '').trim()) return 'Vui lòng nhập ' + label + '.'
  const unfinished = [...TERMS].find(({ key }) => String(draft[key]).toLowerCase().includes('[điền'))
  if (unfinished) return 'Còn chỗ [điền ...] ở phần ' + unfinished.label + '.'
  return ''
}
