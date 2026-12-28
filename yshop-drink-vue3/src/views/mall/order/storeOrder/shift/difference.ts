import { formatMoney } from '@/utils/formatMoney'

/** Chênh lệch giữa tiền đếm được và sổ, đọc được mà không cần hiểu dấu âm. */
export const describeDifference = (value: string) =>
  value === '0' ? 'Khớp' : value.startsWith('-') ? `Thiếu ${formatMoney(value.slice(1), 'VND')}` : `Thừa ${formatMoney(value, 'VND')}`
