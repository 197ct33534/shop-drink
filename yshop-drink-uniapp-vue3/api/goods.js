import api from './api'

/**
 * 获得banner列表 
 */
export function shopNearby(data) {
  return api.get('/store/nearby', data, { login: true })
}
/**
 * 获取首页信息
 */
export function menuGoods(data, options) {
  return api.get('/product/products', data, options)
}

export function getShop(shopId, options) {
  return api.get('/store/getShop', { shop_id: shopId }, options)
}

/** Bản chính sách quán đã công bố. Bản cũ vẫn đọc được theo mã lưu trong đơn. */
export function getShopPolicy(id, options) {
  return api.get('/store/policy', { id }, options)
}

export function resolveTable(token, options) {
  return api.get('/store/table/resolve', { token }, options)
}

export function getTableMenuProduct(id, options) {
  return api.get(`/product/detail/${id}`, {}, options)
}

export function quoteTableMenu(data, options) {
  return api.post('/store/table/quote', data, options)
}

export function createTableOrder(data, options) {
  return api.post('/store/table/orders', data, options)
}

export function getTableOrderReceipt(data, options) {
  return api.post('/store/table/orders/receipt', data, options)
}

export function createTableOrderVietQr(data, options) {
  return api.post('/store/table/orders/vietqr', data, options)
}


export function quoteGuestDelivery(data, options) {
  return api.post('/store/delivery/orders/quote', data, options)
}

export function createGuestDelivery(data, options) {
  return api.post('/store/delivery/orders', data, options)
}

export function getGuestDeliveryReceipt(data, options) {
  return api.post('/store/delivery/orders/receipt', data, options)
}

export function createGuestDeliveryVietQr(data, options) {
  return api.post('/store/delivery/orders/vietqr', data, options)
}
