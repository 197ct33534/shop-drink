// Luồng khách thành viên (đăng nhập, ví, điểm) chưa mở bán. Khi build không bật VITE_MEMBER_APP_ENABLED,
// bản H5 chỉ mở thực đơn từ QR bàn, các địa chỉ khác được đưa về trang mời quét mã.
const GUEST_ROUTE = '/pages/table-menu/table-menu'

export const memberAppEnabled = import.meta.env.VITE_MEMBER_APP_ENABLED === 'true'

export function needsGuestRoute(hash, enabled = memberAppEnabled) {
  return !enabled && hash.replace(/^#/, '').split('?')[0] !== GUEST_ROUTE
}

// #ifdef H5
// Chạy trước khi router đọc địa chỉ. Khách tự sửa địa chỉ sau đó thì tải lại trang mời quét mã.
if (needsGuestRoute(location.hash)) location.replace('#' + GUEST_ROUTE)
window.addEventListener('hashchange', () => {
  if (!needsGuestRoute(location.hash)) return
  location.replace('#' + GUEST_ROUTE)
  location.reload()
})
// #endif
