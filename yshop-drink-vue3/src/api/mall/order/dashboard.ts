import request from '@/config/axios'

export interface DashboardSales {
  orders: number
  cups: number
  averageValue: string
}

export interface DashboardRevenueDay {
  date: string
  net: string
}

export interface DashboardDrink {
  title: string | null
  cups: number
}

export interface OwnerDashboard {
  today: DashboardSales
  yesterday: DashboardSales
  revenue: DashboardRevenueDay[]
  topToday: DashboardDrink[]
  topWeek: DashboardDrink[]
  queue: { pending: number; preparing: number }
}

export const getOwnerDashboard = (shopId: number, silent = false) =>
  request.get<OwnerDashboard>({
    url: '/order/store-order/dashboard',
    params: { shopId },
    silent
  })
