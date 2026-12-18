const rules = [
  { keys: ['matcha'], tint: '#8dbf5a' },
  { keys: ['bac xiu'], tint: '#c9a27a', pearls: false },
  { keys: ['ca phe', 'cafe', 'coffee'], tint: '#6f4a2f', pearls: false },
  { keys: ['ca cao', 'cacao', 'socola', 'chocolate'], tint: '#7b4b36', pearls: false },
  { keys: ['dao'], tint: '#f4a261', pearls: false },
  { keys: ['vai'], tint: '#f3b6c4', pearls: false },
  { keys: ['tra sua', 'milk tea'], tint: '#d2a679', pearls: true },
]

export function normalizeDrinkName(name) {
  return (name ?? '').normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/đ/g, 'd')
}

export function drinkVisual(name) {
  const normalized = normalizeDrinkName(name)
  const rule = rules.find(({ keys }) => keys.some(key => normalized.includes(key)))
  const tint = rule?.tint ?? '#e2b07a'
  const channels = tint.slice(1).match(/../g).map(value => Math.round(parseInt(value, 16) * 0.16 + 255 * 0.84))
  const tile = `rgb(${channels.join(', ')})`
  return { tint, tile, pearls: rule?.pearls ?? normalized.includes('tran chau') }
}
