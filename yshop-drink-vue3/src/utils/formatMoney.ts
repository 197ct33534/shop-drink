export type MoneyCurrency = 'CNY' | 'VND'
export type MoneyAmount = number | string | null | undefined

const decimalPattern = /^(-?)([0-9]+)(?:\.([0-9]+))?$/
const vndAmountPattern = /^0*([0-9]{1,9})(?:\.0+)?$/

export function resolveMoneyCurrency(currency?: string | null): MoneyCurrency | undefined {
  const configuredCurrency = currency === undefined ? import.meta.env.VITE_ORDER_CURRENCY : currency
  return configuredCurrency === 'VND' || configuredCurrency === 'CNY' ? configuredCurrency : undefined
}

export function formatMoney(value: MoneyAmount, currency?: string | null): string {
  const amount = decimalPattern.exec(String(value ?? '').trim())
  if (!amount) return '—'

  const [, sign, whole, fraction = ''] = amount
  const digits = whole.replace(/^0+(?=[0-9])/, '').replace(/\B(?=(?:[0-9]{3})+(?![0-9]))/g, '.')
  const integer = sign + digits

  switch (resolveMoneyCurrency(currency)) {
    case 'VND':
      return /[1-9]/.test(fraction)
        ? `${integer},${fraction} ₫ (số tiền không nguyên)`
        : `${integer} ₫`
    case 'CNY': {
      const cents = fraction.replace(/0+$/, '').padEnd(2, '0')
      return `${integer},${cents} CN¥`
    }
    default:
      return `${integer}${fraction ? ',' + fraction : ''} (chưa rõ đơn vị)`
  }
}

export function normalizeVndAmount(value: MoneyAmount): string | undefined {
  const match = vndAmountPattern.exec(String(value ?? '').trim())
  return match?.[1]
}
