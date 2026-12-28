// Giỏ hàng bán tại quầy: chọn tùy chọn, tách ly theo ghi chú, giữ yêu cầu khi chưa rõ kết quả.
import test from 'node:test'
import assert from 'node:assert/strict'
import {
  applyQuote, cartTotal, describeChoices, findVariant, initialChoices, isChoiceAvailable, lineKey, newRequestId, orderItems, putLine,
  quantityElsewhere, sendOutcome
} from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/counter/cart.mjs'

const drink = {
  groups: [{ name: 'Size', values: ['M', 'L'] }, { name: 'Đường', values: ['50%', '100%'] }, { name: 'Đá', values: ['50%'] }],
  variants: [{ sku: '50%,50%,M', price: '30000', stock: 5 }, { sku: '100%,50%,M', price: '30000', stock: 0 }, { sku: '50%,50%,L', price: '35000', stock: 2 }],
}
const line = (change = {}) => ({ productId: 1, sku: 'M', name: 'Trà', options: [], choices: [], price: 30000, quantity: 1, note: '', ...change })
const failure = code => Object.assign(new Error('x'), { code })

test('Tìm đúng dòng giá dù thứ tự nhãn trong SKU khác thứ tự nhóm', () => {
  assert.equal(findVariant(drink, ['M', '50%', '50%']).price, '30000')
  assert.equal(findVariant(drink, ['L', '50%', '50%']).price, '35000')
  assert.equal(findVariant(drink, ['L', '100%', '50%']), undefined)
  assert.equal(findVariant(drink, ['M', '', '50%']), undefined)
  assert.equal(findVariant({ groups: [], variants: [{ sku: '', price: '1', stock: 1 }] }, []).price, '1')
})

test('Khóa lựa chọn đã hết hàng, chọn sẵn nhóm chỉ có một giá trị', () => {
  const choices = initialChoices(drink)
  assert.deepEqual(choices, ['', '', '50%'])
  assert.equal(isChoiceAvailable(drink, choices, 0, 'L'), true)
  assert.equal(isChoiceAvailable(drink, choices, 1, '100%'), false, 'chỉ còn dòng đã hết hàng')
  assert.equal(isChoiceAvailable(drink, choices, 1, '50%'), true)
  assert.deepEqual(describeChoices(drink, ['M', '50%', '50%']), ['M', '50% đường', '50% đá'])
})

test('Cùng ghi chú thì gộp ly, khác ghi chú thì tách dòng', () => {
  let lines = putLine([], line({ note: ' Ít đá ' }))
  lines = putLine(lines, line({ note: 'Ít đá', quantity: 2 }))
  lines = putLine(lines, line({ note: 'Không đường' }))
  assert.deepEqual(orderItems(lines), [{ productId: 1, sku: 'M', quantity: 3, note: 'Ít đá' }, { productId: 1, sku: 'M', quantity: 1, note: 'Không đường' }])
  assert.equal(cartTotal(lines), 120000)
  assert.equal(quantityElsewhere(lines, 1, 'M', lineKey(lines[0])), 1)
  assert.equal(quantityElsewhere(lines, 1, 'M'), 4)
})

test('Sửa một dòng giữ nguyên vị trí, sửa thành trùng dòng khác thì gộp lại', () => {
  const lines = [line({ note: 'A' }), line({ note: 'B', quantity: 2 }), line({ note: 'C' })]
  assert.deepEqual(putLine(lines, line({ note: 'D' }), lineKey(lines[1])).map(item => item.note), ['A', 'D', 'C'])
  const merged = putLine(lines, line({ note: 'A', quantity: 2 }), lineKey(lines[1]))
  assert.deepEqual(merged.map(item => [item.note, item.quantity]), [['A', 3], ['C', 1]])
  assert.deepEqual(putLine(lines, line({ note: 'A', quantity: 5 }), lineKey(lines[0])).map(item => item.quantity), [5, 2, 1])
})

test('Áp giá mới, từ chối báo giá không khớp giỏ', () => {
  const lines = [line(), line({ note: 'Ít đá', quantity: 2 })]
  const item = { productId: 1, sku: 'M', unitPrice: '35000' }
  const quote = { items: [{ ...item, quantity: 1 }, { ...item, quantity: 2 }], total: '105000' }
  assert.equal(cartTotal(applyQuote(lines, quote)), 105000)
  for (const broken of [{ ...quote, total: '105001' }, { ...quote, items: quote.items.slice(1) }, { ...quote, items: [...quote.items].reverse() }]) assert.equal(applyQuote(lines, broken), null)
})

test('Chưa rõ kết quả thì giữ yêu cầu, chỉ mở giỏ khi chắc chắn chưa có đơn', () => {
  for (const error of [undefined, new Error('Network Error'), failure('ERR_NETWORK'), failure('ECONNABORTED'), failure(500), failure(901), failure(429), failure(1009000104), 'error']) {
    assert.equal(sendOutcome(error), 'unknown', String(error?.code ?? error))
  }
  assert.equal(sendOutcome(failure(1009000101)), 'price')
  assert.equal(sendOutcome(failure(409), true), 'conflict')
  for (const code of [400, 403, 404, 1009000102, 1009000105]) assert.equal(sendOutcome(failure(code)), 'rejected', String(code))
  assert.equal(sendOutcome(failure(403), true), 'unknown')
})

test('Mã yêu cầu hợp lệ với máy chủ và không trùng', () => {
  const ids = Array.from({ length: 100 }, newRequestId)
  assert.equal(new Set(ids).size, 100)
  ids.forEach(id => assert.match(id, /^[A-Za-z0-9_-]{22,64}$/))
})
