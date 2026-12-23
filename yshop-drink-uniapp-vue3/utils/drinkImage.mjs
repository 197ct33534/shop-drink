export function drinkImageUrl(src, apiUrl) {
  const url = src?.trim() || ''
  if (!url || url.includes('fixture-vn-catalog-placeholder.png')) return ''
  if (url.startsWith('/admin-api/') && /^https?:\/\//i.test(apiUrl)) {
    return new URL(url, apiUrl).href
  }
  return url
}

export function lineImage(products, line) {
  const product = products.find(item => line.productId == null
    ? item.storeName === line.name
    : String(item.id) === String(line.productId))
  return product?.image || ''
}
