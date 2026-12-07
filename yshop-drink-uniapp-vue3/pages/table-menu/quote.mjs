const maxOrderAmount = 999_999_999
const itemKey = ({ productId, sku }) => JSON.stringify([Number(productId), sku])

export function vndAmount(value) {
  if (typeof value === 'string' && /^\d+(?:\.0+)?$/.test(value)) {
    value = Number(value)
  }
  return Number.isSafeInteger(value) && value >= 0 && value <= maxOrderAmount ? value : null
}

export function reconcileQuote(quote, table, requested, usesVoucher = false) {
  if (quote?.currency !== 'VND' || Number(quote.tableId) !== table.id ||
      Number(quote.shopId) !== table.shopId || !Array.isArray(quote.items) ||
      quote.items.length !== requested.length) return null

  const pending = new Map(requested.map(item => [itemKey(item), item]))
  const items = []
  let total = 0
  for (const line of quote.items) {
    const key = itemKey(line)
    const unitPrice = vndAmount(line.unitPrice)
    const lineTotal = vndAmount(line.lineTotal)
    const request = pending.get(key)
    if (unitPrice == null || lineTotal == null || !request ||
        line.quantity !== request.quantity || (line.note ?? '') !== (request.note ?? '') ||
        lineTotal !== unitPrice * line.quantity ||
        typeof line.name !== 'string' || !line.name.trim()) return null
    pending.delete(key)
    total += lineTotal
    items.push({ key, name: line.name, quantity: line.quantity, unitPrice, lineTotal,
      ...(line.note ? { note: line.note } : {}) })
  }
  const payable = vndAmount(quote.total)
  if (pending.size || vndAmount(total) == null || payable == null) return null
  if (!usesVoucher) return total === payable ? { items, total } : null

  const discount = vndAmount(quote.discount)
  if (vndAmount(quote.subtotal) !== total || discount == null || payable <= 0 || total - discount !== payable) return null
  return { items, subtotal: total, discount, total: payable }
}
