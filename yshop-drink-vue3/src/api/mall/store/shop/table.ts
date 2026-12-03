import request from '@/config/axios'

export interface ShopTable {
  id: number
  shopId: number
  label: string
  enabled: boolean
  token: string
}

const route = '/store/table'

export const listShopTables = (shopId: number): Promise<ShopTable[]> =>
  request.get({ url: route + '/list', params: { shopId } })

export const createShopTable = (shopId: number, label: string): Promise<ShopTable> =>
  request.post({ url: route + '/create', data: { shopId, label } })

export const setShopTableEnabled = (id: number, enabled: boolean): Promise<ShopTable> =>
  request.put({ url: route + '/set-enabled', data: { id, enabled } })

export const rotateShopTableToken = (id: number): Promise<ShopTable> =>
  request.put({ url: route + '/rotate', params: { id } })
