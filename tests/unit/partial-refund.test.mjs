// Hoàn từng món: số tiền trên màn hình, khi nào hiện nút, phiếu và tem sau khi hoàn.
import test from 'node:test'
import assert from 'node:assert/strict'
import { canReturnItems, cupsLeft, pickedReturn, picksEverything, returnAmount } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/refund/partialRefund.mjs'
import { loadOrderCups } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/labelBatch.mjs'
import { renderOrderSlip } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/slip/orderSlip.mjs'

const line = (id, unitPrice, quantity, returned = 0) => ({ id, unitPrice: String(unitPrice), quantity, returned })
const source = (lines, discount = 0, refunded = 0) => {
  const subtotal = lines.reduce((sum, item) => sum + Number(item.unitPrice) * item.quantity, 0)
  return { subtotal: String(subtotal), discount: String(discount), amount: String(subtotal - discount), refunded: String(refunded), lines }
}

test('Hoàn từng ly tới hết luôn cộng đúng số khách đã trả', () => {
  let refunded = 0; const parts = []
  for (let returned = 0; returned < 3; returned++) {
    const part = returnAmount(source([line(1, 33335, 3, returned)], 12511, refunded), { 1: 1 })
    assert.equal(Number(part.subtotal) - Number(part.discount), Number(part.amount)); parts.push(Number(part.amount)); refunded += Number(part.amount)
  }
  assert.deepEqual(parts, [29165, 29164, 29165]); assert.equal(refunded, 100005 - 12511)
})

test('Chỉ gửi dòng có chọn, và biết khi nào đã chọn hết đơn', () => {
  const first = source([line(1, 30000, 2, 1), line(2, 25000, 1)]); const second = source([line(1, 30000, 1)])
  assert.deepEqual(pickedReturn(first, { 1: 1, 2: 0 }), [{ lineId: 1, quantity: 1 }])
  assert.equal(picksEverything([first], { 1: 1, 2: 1 }), true); assert.equal(picksEverything([first], { 1: 1 }), false)
  assert.equal(picksEverything([first, second], { 1: 1, 2: 1 }), false)
  assert.deepEqual([cupsLeft(line(1, 1, 3, 2)), cupsLeft({ quantity: 2 })], [1, 2])
})

test('Nút hoàn món chỉ hiện với đơn đã thu tại quầy và còn hơn một ly', () => {
  const order = { paymentStatus: 'PAID', preparationStatus: 'COMPLETED', paymentMethod: 'cash', currency: 'VND', items: [{ quantity: 2 }] }
  assert.equal(canReturnItems(order), true); assert.equal(canReturnItems({ ...order, items: undefined }), true)
  for (const change of [{ paymentStatus: 'UNPAID' }, { paymentStatus: 'PARTIALLY_PAID' }, { paymentStatus: 'REFUNDED' }, { preparationStatus: 'CANCELED' },
    { paymentMethod: 'vietqr_simulated' }, { currency: 'CNY' }, { items: [{ quantity: 1 }] }, { items: [{ quantity: 2, returned: 1 }] }]) assert.equal(canReturnItems({ ...order, ...change }), false, JSON.stringify(change))
})

test('In cả đơn vẫn chạy khi có ly đã hoàn, và vẫn báo khi thiếu tem', async () => {
  const cups = [1, 2].map(cupNumber => ({ id: cupNumber, cupNumber, totalCups: 3, labelCount: 2, status: 'PENDING', attempt: 0 }))
  assert.equal((await loadOrderCups(async () => ({ list: cups, total: 2 }))).length, 2)
  await assert.rejects(loadOrderCups(async () => ({ list: cups.slice(1), total: 1 })), /1\/2 ly/)
})

test('Phiếu in lại ghi từng lần hoàn và số tiền còn lại', () => {
  const slip = { id: 1, orderId: 'abc', numberId: 7, kind: 'PAID', earlierPrints: 1, printedAt: 0, shopName: 'Tiệm Trà', place: 'Bàn 01', createTime: 0, items: [], subtotal: '85000', discount: '0',
    total: '85000', paymentStatus: 'PAID', paymentMethod: 'cash', paidAt: 0, tendered: null, change: null, cashier: 'Hà', refunded: '30000',
    refunds: [{ paymentMethod: 'bank_transfer', amount: '30000', items: [{ name: '<b>Trà</b>', quantity: 1 }] }] }
  const html = renderOrderSlip(slip, 58)
  assert.match(html, /Đã hoàn · Chuyển khoản<\/span><span>-30\.000/); assert.match(html, /1 x &lt;b&gt;Trà/); assert.match(html, /Còn lại sau khi hoàn<\/span><span>55\.000 ₫/)
  assert.doesNotMatch(renderOrderSlip({ ...slip, kind: 'CANCELED', paymentStatus: 'REFUNDED', refunded: '85000' }, 58), /Còn lại sau khi hoàn/)
  assert.doesNotMatch(renderOrderSlip({ ...slip, refunds: undefined, refunded: undefined }, 58), /hoàn/)
})
