// Tách tiền: số tiền từng phần, nút hiển thị, phiếu, thu chung và biên nhận của khách.
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { partOf, pickedLines, splitAction, unpaidCups } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/split/split.mjs'
import { collectable } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/tables/tableMap.mjs'
import { renderOrderSlip } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/slip/orderSlip.mjs'

/** `lines` là [giá, số ly]. */
function order(lines, discount) {
  const subtotal = lines.reduce((sum, [price, quantity]) => sum + price * quantity, 0)
  return { subtotal: String(subtotal), discount: String(discount), remaining: String(subtotal - discount),
    lines: lines.map(([price, quantity], id) => ({ id: id + 1, unitPrice: String(price), quantity, paidQuantity: 0 })) }
}
function pay(target, picked) {
  const part = partOf(target, picked); target.remaining = part.remaining
  target.lines.forEach(line => { line.paidQuantity += picked[line.id] ?? 0 })
  return part
}

test('Cùng kết quả với máy chủ ở các ca đã kiểm trong SplitAllocationTest', () => {
  const three = order([[30000, 3]], 10)
  assert.deepEqual([1, 1, 1].map(cups => pay(three, { 1: cups }).amount), ['29997', '29996', '29997']); assert.equal(three.remaining, '0')
  const two = order([[100, 2]], 1); assert.deepEqual([pay(two, { 1: 1 }), pay(two, { 1: 1 }).amount], [{ subtotal: '100', discount: '1', amount: '99', remaining: '100' }, '100'])
  const largest = order([[999_999_992, 1], [3, 1], [4, 1]], 999_999_998)
  assert.equal([1, 2, 3].reduce((sum, id) => sum + Number(pay(largest, { [id]: 1 }).amount), 0), 1); assert.equal(largest.remaining, '0')
  assert.equal(partOf(order([[0, 1]], 0), { 1: 1 }).amount, '0')
})

test('Tách kiểu nào thì các phần cộng lại cũng đúng số phải trả', () => {
  let state = 7; const random = n => { state = (state * 1103515245 + 12345) % 2147483648; return state % n }
  for (let round = 0; round < 2000; round++) {
    const lines = Array.from({ length: 1 + random(5) }, () => [random(90001), 1 + random(6)])
    const target = order(lines, 0); target.discount = String(random(Number(target.subtotal) + 1)); target.remaining = String(target.subtotal - target.discount)
    const total = Number(target.remaining); let collected = 0
    while (target.lines.some(unpaidCups)) {
      const part = pay(target, Object.fromEntries(target.lines.map(line => [line.id, random(unpaidCups(line) + 1)])))
      assert.ok(Number(part.amount) >= 0 && Number(part.discount) >= 0); collected += Number(part.amount)
      assert.equal(collected + Number(target.remaining), total)
    }
    assert.deepEqual([collected, target.remaining], [total, '0'])
  }
})

test('Chỉ gửi các dòng có chọn ly', () => {
  assert.deepEqual(pickedLines(order([[1, 2], [1, 2], [1, 2]], 0), { 1: 0, 2: 2 }), [{ lineId: 2, quantity: 2 }])
})

test('Nút tách tiền theo cờ chi nhánh, trạng thái và số ly', () => {
  const row = (change = {}) => ({ paymentStatus: 'UNPAID', preparationStatus: 'PENDING', items: [{ quantity: 2 }], ...change })
  const partial = { paymentStatus: 'PARTIALLY_PAID', collected: '1' }
  assert.deepEqual([splitAction(row(), true), splitAction(row(), false), splitAction(row({ items: [{ quantity: 1 }] }), true), splitAction(row({ items: undefined }), true)], ['split', undefined, undefined, 'split'])
  assert.deepEqual([splitAction(row(partial), true), splitAction(row(partial), false), splitAction(row({ paymentStatus: 'PAID' }), true)], ['split', 'view', undefined])
  assert.equal(splitAction(row({ paymentStatus: 'PAID', collected: '2' }), true), 'view')
  assert.equal(splitAction(row({ ...partial, paymentStatus: 'REFUND_REVIEW', preparationStatus: 'CANCELED' }), true), 'view')
})

test('Thu chung cộng số còn lại của đơn đã thu một phần', () => {
  const row = (id, total, change) => ({ id, total, paymentStatus: 'UNPAID', preparationStatus: 'PENDING', ...change })
  const { orders, total } = collectable([row(1, '30000'), row(2, '90000', { paymentStatus: 'PARTIALLY_PAID', remaining: '52494' }), row(3, '1', { paymentStatus: 'PAID', remaining: '0' })])
  assert.deepEqual([orders.map(({ id }) => id), total], [[1, 2], '82494'])
})

test('Phiếu ghi từng lần thu, số đã thu và còn phải trả', () => {
  const payment = (seq, paymentMethod, amount, tendered, change) => ({ seq, paymentMethod, amount, tendered, change })
  const slip = change => renderOrderSlip({ orderId: 'a', numberId: 5, kind: 'PARTIAL', earlierPrints: 0, printedAt: 0, shopName: 'Quán', place: 'Bàn 1', createTime: 0, items: [], subtotal: '90000', discount: '0', total: '90000',
    paymentStatus: 'PARTIALLY_PAID', paymentMethod: null, paidAt: null, tendered: null, change: null, cashier: null, collected: '30000', remaining: '60000', payments: [payment(1, 'cash', '30000', '50000', '20000')], ...change }, 80)
    .replace(/<style>.*?<\/style>/s, '').replace(/<[^>]+>/g, '|').replace(/\s*\|[\s|]*/g, '|')
  const partial = slip()
  for (const text of ['PHIẾU TẠM TÍNH', 'ĐÃ THU MỘT PHẦN', 'Lần 1 · Tiền mặt|30.000', 'Khách đưa 50.000, thối 20.000', 'Đã thu|30.000', 'Còn phải trả|60.000 ₫']) assert.ok(partial.includes(text), text + partial)
  const paid = slip({ kind: 'PAID', paymentStatus: 'PAID', paymentMethod: 'mixed', collected: '90000', remaining: '0', payments: [payment(1, 'cash', '30000', null, null), payment(2, 'bank_transfer', '60000', null, null)] })
  assert.match(paid, /ĐÃ THANH TOÁN.*Lần 1 · Tiền mặt\|30\.000.*Lần 2 · Chuyển khoản\|60\.000/); assert.doesNotMatch(paid, /Còn phải trả|Phương thức\||undefined|null/)
})

test('Biên nhận của khách đọc được trạng thái thu một phần và không mời trả cả đơn', async () => {
  // Tệp dùng biến môi trường của Vite, nên thay trước khi nạp bằng node.
  const folder = new URL('../../yshop-drink-uniapp-vue3/pages/table-menu/', import.meta.url)
  const source = readFileSync(new URL('receipt.mjs', folder), 'utf8').replace(/import\.meta\.env\.\w+/g, "'true'").replace(/'\.\/(\w+\.mjs)'/g, (_, name) => `'${new URL(name, folder).href}'`)
  const { parseReceipt } = await import('data:text/javascript;base64,' + Buffer.from(source).toString('base64'))
  const orderId = 'a'.repeat(32)
  const read = change => parseReceipt({ orderId, numberId: 5, currency: 'VND', subtotal: '90000', discount: '0', total: '90000', tableLabel: 'Bàn 1', preparationStatus: 'PENDING', items: [], ...change }, orderId)
  const partial = read({ paymentStatus: 'PARTIALLY_PAID', remaining: '60000' })
  assert.deepEqual([partial.payment, partial.remaining, partial.canPay, partial.total], ['Đã thanh toán một phần', 60000, false, '90000'])
  assert.equal(read({ paymentStatus: 'PARTIALLY_PAID' }).payment, 'Đã thanh toán một phần', 'thiếu số còn lại vẫn đọc được')
  const unpaid = read({ paymentStatus: 'UNPAID' }); assert.deepEqual([unpaid.canPay, 'remaining' in unpaid], [true, false])
})
