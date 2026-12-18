import { useI18n } from '@/hooks/web/useI18n'
import { useLocaleStore } from '@/store/modules/locale'

const vietnamese = {
  'setting.projectSetting': 'Cài đặt giao diện',
  'setting.theme': 'Sáng và tối',
  'setting.layout': 'Bố cục',
  'setting.systemTheme': 'Màu chủ đạo',
  'setting.headerTheme': 'Màu thanh đầu trang',
  'setting.menuTheme': 'Màu nền menu',
  'setting.interfaceDisplay': 'Hiển thị',
  'setting.breadcrumb': 'Đường dẫn trang',
  'setting.breadcrumbIcon': 'Biểu tượng đường dẫn',
  'setting.hamburgerIcon': 'Nút thu gọn menu',
  'setting.screenfullIcon': 'Nút toàn màn hình',
  'setting.sizeIcon': 'Nút chỉnh cỡ giao diện',
  'setting.localeIcon': 'Nút đổi ngôn ngữ',
  'setting.messageIcon': 'Nút thông báo',
  'setting.tagsView': 'Thanh thẻ trang',
  'setting.tagsViewIcon': 'Biểu tượng thẻ trang',
  'setting.logo': 'Logo Shop Drink',
  'setting.uniqueOpened': 'Chỉ mở một nhóm menu',
  'setting.fixedHeader': 'Cố định đầu trang',
  'setting.footer': 'Chân trang',
  'setting.greyMode': 'Chế độ đơn sắc',
  'setting.fixedMenu': 'Cố định menu',
  'watermark.watermark': 'Dấu chìm',
  'setting.copy': 'Sao chép cấu hình',
  'setting.copySuccess': 'Đã sao chép cấu hình.',
  'setting.copyFailed': 'Không sao chép được cấu hình.',
  'setting.clearAndReset': 'Khôi phục mặc định'
}

export function useSettingLabels() {
  const { t } = useI18n()
  const locale = useLocaleStore()
  return (key: keyof typeof vietnamese) =>
    locale.currentLocale.lang === 'vi' ? vietnamese[key] : t(key)
}
