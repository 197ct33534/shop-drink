import request from '@/config/axios'

/** Giờ dạng HH:mm. Giờ đóng nhỏ hơn hoặc bằng giờ mở nghĩa là đóng vào hôm sau. */
export interface HoursWindow {
  opensAt: string
  closesAt: string
}

export interface WeeklyHours {
  /** 1 là thứ Hai, 7 là Chủ nhật. */
  weekday: number
  windows: HoursWindow[]
}

export interface SpecialHours {
  /** Dạng YYYY-MM-DD. Không có khung giờ nghĩa là nghỉ cả ngày. */
  day: string
  note?: string | null
  windows: HoursWindow[]
}

export interface ShopHoursDraft {
  weeklyEnabled: boolean
  weekly: WeeklyHours[]
  specialDays: SpecialHours[]
}

export interface OrderingStatus {
  state: 'OPEN' | 'OUTSIDE_HOURS' | 'DAY_OFF' | 'PAUSED'
  /** Câu khách sẽ thấy. Trống khi đang nhận đơn. */
  message?: string
  reopensAt?: number
}

export interface ShopHoursConfig {
  shopId: number
  version: number
  hours: ShopHoursDraft
  updatedBy: string | null
  updatedAt: number | null
  current: OrderingStatus
}

export interface OrderingDesk {
  shopId: number
  current: OrderingStatus
  pause: { reason: string; pausedBy: string | null; pausedAt: number; resumeAt: number | null } | null
  /** Giờ máy chủ. */
  now: number
}

const route = '/store/hours'

export const getShopHours = (shopId: number) =>
  request.get<ShopHoursConfig>({ url: route + '/config', params: { shopId } })

export const saveShopHours = (shopId: number, version: number, hours: ShopHoursDraft) =>
  request.put<ShopHoursConfig>({ url: route + '/config', data: { shopId, version, hours } })

/** Khách sẽ thấy gì vào lúc `at` nếu lưu lịch này. Lỗi trả về cho màn hình tự hiện. */
export const previewShopHours = (shopId: number, hours: ShopHoursDraft, at?: number) =>
  request.post<OrderingStatus>({ url: route + '/preview', data: { shopId, hours, at }, silent: true })

export const getOrderingDesk = (shopId: number, silent = false) =>
  request.get<OrderingDesk>({ url: route + '/desk', params: { shopId }, silent })

/** `resumeAt` trống nghĩa là chờ nhân viên mở lại. */
export const pauseOrdering = (shopId: number, reason: string, resumeAt?: number) =>
  request.put<OrderingDesk>({ url: route + '/pause', data: { shopId, reason, resumeAt } })

export const resumeOrdering = (shopId: number) =>
  request.put<OrderingDesk>({ url: route + '/resume', data: { shopId } })
