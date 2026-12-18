// Hình ly theo tên món. Đặc tả: demo/design/drink-cup.md
export interface DrinkVisual {
  tint: string
  tile: string
  pearls: boolean
}

const RULES: Array<{ keys: string[]; tint: string; pearls?: boolean }> = [
  { keys: ['matcha'], tint: '#8dbf5a' },
  { keys: ['bac xiu'], tint: '#c9a27a', pearls: false },
  { keys: ['ca phe', 'cafe', 'coffee'], tint: '#6f4a2f', pearls: false },
  { keys: ['ca cao', 'cacao', 'socola', 'chocolate'], tint: '#7b4b36', pearls: false },
  { keys: ['dao'], tint: '#f4a261', pearls: false },
  { keys: ['vai'], tint: '#f3b6c4', pearls: false },
  { keys: ['tra sua', 'milk tea'], tint: '#d2a679', pearls: true }
]
const DEFAULT_TINT = '#e2b07a'

export const normalizeDrinkName = (name?: string | null): string =>
  (name || '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd')
    .replace(/Đ/g, 'D')
    .toLowerCase()

const mixWithWhite = (hex: string, ratio: number): string => {
  const n = parseInt(hex.slice(1), 16)
  const ch = (shift: number) => Math.round(((n >> shift) & 255) * ratio + 255 * (1 - ratio))
  return `rgb(${ch(16)}, ${ch(8)}, ${ch(0)})`
}

export const drinkVisual = (name?: string | null): DrinkVisual => {
  const key = normalizeDrinkName(name)
  const rule = RULES.find((r) => r.keys.some((k) => key.includes(k)))
  const tint = rule?.tint || DEFAULT_TINT
  const pearls = rule?.pearls ?? key.includes('tran chau')
  return { tint, tile: mixWithWhite(tint, 0.16), pearls: pearls || key.includes('tran chau') }
}
