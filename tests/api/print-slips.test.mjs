// Phiếu theo khách và phiếu cả bàn (PRN-07). Cần YSHOP_SPLIT_PAYMENT_SHOP_IDS gồm 91001.
import test from 'node:test'
import assert from 'node:assert/strict'
import { SHOP, admin, app, staff, manager, product, table, tableOrder, sql, num, uid, vietQrWebhook } from './lib.mjs'
import { partOf, pickedLines } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/split/split.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const base = '/order/store-order/'
const VOUCHER = 'VND06TEST' // Giảm 12,51% ở chi nhánh mẫu
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const post = (path, body, token = owner) => admin('POST', base + path, { token, body })
const act = (order, action, body) => admin('PUT', base + 'guest-' + action, { token: owner, body: { id: order.id, shopId: SHOP, ...body } })
const cash = (order, amount = order.total, tendered) => act(order, 'cash', { amount, tendered })
const slip = (order, paymentSeq, token) => post('order-slip/print', { id: order.id, shopId: SHOP, paymentSeq }, token)
const tableSlip = (at, orders, token) => post('order-slip/print-table', { shopId: SHOP, tableId: at.id, orderIds: orders.map(order => order.id) }, token)
const collect = async (at, orders, tendered) => check(await post('desk-tables/collect', { shopId: SHOP, tableId: at.id, orderIds: orders.map(order => order.id),
  amount: String(orders.reduce((sum, order) => sum + Number(order.total), 0)), tendered, method: 'cash', requestId: uid() }))
async function pay(order, cups, { method = 'cash', tendered } = {}) {
  const view = check(await admin('GET', `${base}split-payment?id=${order.id}&shopId=${SHOP}`, { token: owner }))
  const picked = Object.fromEntries(view.lines.map((line, index) => [line.id, cups[index] ?? 0]))
  return check(await post('split-payment/collect', { id: order.id, shopId: SHOP, lines: pickedLines(view, picked), amount: partOf(view, picked).amount, collected: view.collected, tendered, method, requestId: uid() }))
}
async function qr(at, lines, voucher) {
  const items = lines.map(([price, quantity]) => ({ item: product({ price }), quantity })); const subtotal = lines.reduce((sum, [price, quantity]) => sum + price * quantity, 0)
  const order = await tableOrder({ items, at, total: subtotal - (voucher ? Math.round(subtotal * 1251 / 10000) : 0), ...(voucher ? { voucherCode: VOUCHER } : {}) }); check(order)
  return { ...order, numberId: order.data.numberId, titles: items.map(({ item }) => item.title) }
}
/** Mọi thứ của đơn và sổ, để chắc chắn in phiếu không đổi gì. */
const state = orders => sql(`SELECT * FROM yshop_store_order WHERE id IN (${orders.map(order => order.id)}) ORDER BY id; SELECT * FROM yshop_store_guest_cash_ledger WHERE order_id IN (${orders.map(order => order.id)}) ORDER BY id`)

test('Phiếu theo khách: đúng món, giảm giá, tiền đưa của từng lần thu và cộng lại bằng cả đơn', async () => {
  const order = await qr(table(), [[33335, 3], [25001, 1]], true)
  const first = await pay(order, [2, 0], { tendered: '100000' }); check(await slip(order, 1)); const second = await pay(order, [1, 1], { method: 'bank_transfer' })
  const before = state([order]); const [a, b] = [check(await slip(order, 1)), check(await slip(order, 2))]
  assert.deepEqual([a.kind, a.paymentSeq, a.earlierPrints, a.total, a.discount, a.paymentMethod, a.tendered, a.change], ['PAID', 1, 1, first.payment.amount, first.payment.discount, 'cash', '100000', first.payment.change])
  assert.deepEqual(a.items.map(item => [item.name, item.quantity, item.lineTotal]), [[order.titles[0], 2, '66670']])
  assert.deepEqual([b.earlierPrints, b.paymentMethod, b.tendered, b.items.map(item => [item.name, item.quantity])], [0, 'bank_transfer', null, [[order.titles[0], 1], [order.titles[1], 1]]])
  assert.equal(Number(a.total) + Number(b.total), Number(order.total)); assert.equal(Number(b.subtotal) - Number(b.discount), Number(b.total)); assert.ok(a.cashier && b.paidAt)
  for (const view of [a, b]) for (const key of ['payments', 'collected', 'remaining', 'refunds']) assert.ok(!(key in view), key)
  const whole = check(await slip(order)); assert.deepEqual([whole.earlierPrints, whole.total, 'paymentSeq' in whole], [0, order.total, false])
  assert.deepEqual(state([order]), before, 'in không đổi đơn và sổ'); assert.equal(second.payment.seq, 2)
  check(await slip(order, 3), 404); check(await slip(order, 0), 400)
})

test('Phiếu theo khách khi mới thu một phần, đã hoàn món, và sau khi hủy đơn', async () => {
  const order = await qr(table(), [[30000, 4]]); await pay(order, [2]); assert.deepEqual([check(await slip(order, 1)).kind, check(await slip(order)).kind], ['PAID', 'PARTIAL'])
  await pay(order, [2]); const view = check(await admin('GET', `${base}partial-refund?id=${order.id}&shopId=${SHOP}`, { token: owner }))
  check(await post('partial-refund', { id: order.id, shopId: SHOP, paymentSeq: 2, lines: [{ lineId: view.sources[1].lines[0].id, quantity: 1 }], amount: '30000', refunded: '0', method: 'cash', reason: 'Pha nhầm', requestId: uid() }))
  const [a, b] = [check(await slip(order, 1)), check(await slip(order, 2))]
  assert.ok(!('refunded' in a)); assert.deepEqual([b.total, b.refunded, b.refunds.length], ['60000', '30000', 1])
  check(await act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus: 'PAID', expectedRefunded: '30000', expectedPreparationStatus: 'PENDING', refundMethod: 'cash' }))
  const canceled = check(await slip(order, 1)); assert.deepEqual([canceled.kind, canceled.paymentStatus, canceled.earlierPrints], ['CANCELED', 'REFUNDED', 0])
})

test('Khách trả theo số tiền thì phiếu không gán món cho khách đó', async () => {
  const order = await qr(table(), [[30000, 3]]); await pay(order, [1])
  sql(`DELETE FROM yshop_store_order_payment_item WHERE order_id=${order.id}`); check(await cash(order, '60000'))
  const [a, b] = [check(await slip(order, 1)), check(await slip(order, 2))]; assert.deepEqual([a.items, a.total, b.items, b.total], [[], '30000', [], '60000'])
})

test('Phiếu cả bàn: từng đơn gốc, tổng, tiền khách đưa của lần thu chung', async () => {
  const at = table(); const [a, b] = [await qr(at, [[32000, 1]]), await qr(at, [[44000, 2]], true)]; const total = Number(a.total) + Number(b.total)
  const draft = check(await tableSlip(at, [b, a]))
  assert.deepEqual([draft.place, draft.settled, draft.earlierPrints, draft.total, draft.collected, draft.remaining, draft.receipts], [at.label, false, 0, String(total), '0', String(total), []])
  assert.deepEqual(draft.orders.map(order => [order.id, order.orderId, order.numberId, order.total, order.items[0].name]), [a, b].map(order => [order.id, order.orderId, order.numberId, order.total, order.titles[0]]))
  assert.equal(Number(draft.subtotal) - Number(draft.discount), total); assert.ok(draft.shopName && !('refunded' in draft))
  assert.equal(check(await tableSlip(at, [a, b])).earlierPrints, 1)
  await collect(at, [a, b], '200000'); const before = state([a, b]); const paid = check(await tableSlip(at, [a, b], cashier))
  assert.deepEqual([paid.settled, paid.earlierPrints, paid.remaining, paid.receipts.length], [true, 0, '0', 1])
  const [receipt] = paid.receipts; assert.deepEqual([receipt.amount, receipt.tendered, receipt.change, receipt.paymentMethod, receipt.numbers], [String(total), '200000', String(200000 - total), 'cash', [a.numberId, b.numberId]])
  assert.deepEqual(state([a, b]), before, 'in không đổi đơn và sổ')
  const copies = await Promise.all(Array.from({ length: 4 }, () => tableSlip(at, [a, b]))); assert.deepEqual(copies.map(copy => check(copy).earlierPrints).sort(), [1, 2, 3, 4])
})

test('Phiếu cả bàn trộn nhiều cách trả, thu dở, hoàn món và VietQR mô phỏng', async () => {
  const at = table(); const orders = [await qr(at, [[30000, 2]]), await qr(at, [[20000, 2]]), await qr(at, [[25000, 1]]), await qr(at, [[40000, 1]]), await qr(at, [[10000, 1]])]
  const [split, refunded, scanned, joint, open] = orders
  await pay(split, [1], { tendered: '50000' }); check(await cash(refunded, '40000', '50000'))
  const lines = check(await admin('GET', `${base}partial-refund?id=${refunded.id}&shopId=${SHOP}`, { token: owner })).sources[0].lines
  check(await post('partial-refund', { id: refunded.id, shopId: SHOP, lines: [{ lineId: lines[0].id, quantity: 1 }], amount: '20000', refunded: '0', method: 'cash', reason: 'Hết món', requestId: uid() }))
  check(await app('POST', '/store/table/orders/vietqr', { body: { orderId: scanned.orderId, requestId: scanned.requestId } }))
  check(await vietQrWebhook({ orderCode: String(scanned.id), linkId: 'SIM-' + scanned.id, reference: uid(), receiver: 'SIM-SHOP-' + SHOP, amount: scanned.total, currency: 'VND' }))
  const other = await qr(at, [[5000, 1]]); await collect(at, [joint, other], '100000')
  const view = check(await tableSlip(at, orders))
  assert.deepEqual([view.settled, view.total, view.collected, view.remaining, view.refunded], [false, '175000', '135000', '40000', '20000'])
  assert.deepEqual(view.receipts.map(item => [item.paymentMethod, item.amount, item.tendered, item.numbers]), [['cash', '30000', '50000', [split.numberId]], ['cash', '40000', '50000', [refunded.numberId]],
    ['cash', '40000', null, [joint.numberId]], ['vietqr_simulated', '25000', null, [scanned.numberId]]], 'thiếu một đơn của lần thu chung thì không ghi tiền khách đưa')
  assert.equal(view.receipts.reduce((sum, item) => sum + Number(item.amount), 0), Number(view.collected))
  assert.deepEqual(view.orders.map(order => [order.remaining, order.refunds?.length]), [['30000', undefined], ['0', 1], ['0', undefined], ['0', undefined], ['10000', undefined]]); assert.ok(open.id)
})

test('Phiếu cả bàn từ chối đơn của bàn khác, đơn đã hủy và người không được thu tiền', async () => {
  const [at, away] = [table(), table()]; const [a, b, gone, far] = [await qr(at, [[30000, 1]]), await qr(at, [[30000, 1]]), await qr(at, [[30000, 1]]), await qr(away, [[30000, 1]])]
  check(await act(gone, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus: 'UNPAID', expectedPreparationStatus: 'PENDING' }))
  const printed = () => num(`SELECT COUNT(*) FROM yshop_store_receipt_print WHERE order_id IN (${[a, b, gone, far].map(order => order.id)})`)
  for (const orders of [[a, far], [a, gone], [a, { id: 999999999 }]]) check(await tableSlip(at, orders), 409)
  check(await tableSlip(at, []), 400); check(await tableSlip(at, [a, b], barista), 403); check(await tableSlip(at, [a, b], manager({ roleId: 91001, shop: 2 })), 403)
  assert.equal(printed(), 0)
  check(await post('desk-tables/move', { shopId: SHOP, fromTableId: away.id, toTableId: at.id, seenOrderIds: [far.id], merge: true, requestId: uid() }))
  assert.deepEqual(check(await tableSlip(at, [a, far])).orders.map(order => order.id), [a.id, far.id]); check(await tableSlip(away, [far]), 409); assert.equal(printed(), 2)
})
