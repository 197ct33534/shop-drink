const maxOrderAmount = 999_999_999
const itemKey = ({ productId, sku }) => JSON.stringify([Number(productId), sku])

export function vndAmount(value) {
  if (typeof value === 'string' && /^\d+(?:\.0+)?$/.test(value)) {
    value = Number(value)
  }
  return Number.isSafeInteger(value) && value >= 0 && value <= maxOrderAmount ? value : null
}

export function reconcileQuote(quote, table, requested) {
  if (quote?.currency !== 'VND' || Number(quote.tableId) !== table.id ||
      Number(quote.shopId) !== table.shopId || !Array.isArray(quote.items) ||
      quote.items.length !== requested.length) return null

  const pending = new Map(requested.map(item => [itemKey(item), item.quantity]))
  const items = []
  let total = 0
  for (const line of quote.items) {
    const key = itemKey(line)
    const unitPrice = vndAmount(line.unitPrice)
    const lineTotal = vndAmount(line.lineTotal)
    if (unitPrice == null || lineTotal == null || !pending.has(key) ||
        line.quantity !== pending.get(key) || lineTotal !== unitPrice * line.quantity ||
        typeof line.name !== 'string' || !line.name.trim()) return null
    pending.delete(key)
    total += lineTotal
    items.push({ key, name: line.name, quantity: line.quantity, unitPrice, lineTotal })
  }
  return !pending.size && total === vndAmount(quote.total) ? { items, total } : null
}
