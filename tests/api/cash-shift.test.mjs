// Mở và đóng ca, thu chi khác, phiếu tính tiền (POS-10), và kịch bản nghiệm thu một ca trong ROADMAP.
import test from 'node:test'
import assert from 'node:assert/strict'
import { BASE, SHOP, admin, staff, manager, product, table, tableOrder, sql, one, num, uid, stockOf, xlsxRows } from './lib.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const base = '/order/store-order/'
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const act = (order, action, body, token = owner) => admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: order.shopId, ...body } })
const post = (path, body, token = owner) => admin('POST', base + path, { token, body })
const cash = (order, tendered) => act(order, 'cash', { amount: order.total, tendered })
const transfer = order => act(order, 'transfer', { amount: order.total })
const cancel = (order, refundMethod) => act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus: 'PAID', expectedPreparationStatus: 'PENDING', refundMethod })
const slip = (order, token) => post('order-slip/print', { id: order.id, shopId: order.shopId }, token)
const current = async shopId => check(await admin('GET', `${base}cash-shift/current?shopId=${shopId}`, { token: owner }))
const history = async shopId => check(await admin('GET', `${base}cash-shift/history?shopId=${shopId}&pageNo=1&pageSize=10`, { token: owner }))
const open = (shopId, openingCash = '0', token) => post('cash-shift/open', { shopId, openingCash }, token)
const move = (shift, direction, amount, reason, requestId = uid()) => post('cash-shift/movement', { shopId: shift.shopId, shiftId: shift.id, direction, amount, reason, requestId })
const close = (shift, countedCash, { expectedCash = shift.expectedCash, note } = {}, token) => post('cash-shift/close', { shopId: shift.shopId, shiftId: shift.id, countedCash, expectedCash, note }, token)

function branch() {
  const id = product().id
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${id},'QA ${id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,'' FROM yshop_store_shop WHERE id=${SHOP}`)
  return id
}
/** Chỉ chi nhánh mẫu nhận đơn, nên đặt ở đó rồi chuyển sang chi nhánh riêng của test trước khi thu tiền. */
function move2(order, shopId) {
  sql(`UPDATE yshop_store_order SET shop_id=${shopId} WHERE id=${order.id}; UPDATE yshop_store_product SET shop_id=${shopId} WHERE id=${order.item.id};
    UPDATE yshop_store_table SET shop_id=${shopId} WHERE id=${order.at?.id ?? 0}`)
  return { ...order, shopId }
}
async function counter(shopId, { price = 44000, quantity = 1, seated, note, item = product({ price }) } = {}) {
  const at = seated ? table() : undefined; const total = String(price * quantity)
  const order = check(await admin('POST', base + 'counter-create', { token: cashier, body: { shopId: SHOP, serviceMode: seated ? 'DINE_IN' : 'PICKUP', tableId: at?.id,
    items: [{ productId: item.id, sku: item.sku, quantity, ...(note ? { note } : {}) }], requestId: uid(), expectedTotal: total } }))
  return move2({ ...order, item, at }, shopId)
}
async function qr(shopId, quantity = 2) {
  const item = product({ price: 32000 }); const order = await tableOrder({ items: [{ item, quantity }] }); check(order)
  return move2({ ...order, item }, shopId)
}

test('Nghiệm thu một ca: 500.000 đầu ca, ba đơn, một đơn hủy, két còn 608.000', async () => {
  const shopId = branch(); const shift = check(await open(shopId, '500000'))
  assert.deepEqual([shift.status, shift.openingCash, shift.expectedCash], ['OPEN', '500000', '500000'])

  const first = await qr(shopId); check(await cash(first)); check(await act(first, 'prepare', { preparationStatus: 'PREPARING' }))
  const pickup = await counter(shopId); assert.equal(check(await cash(pickup, '100000')).change, '56000')
  check(await act(pickup, 'prepare', { preparationStatus: 'PREPARING' }))
  const seated = await counter(shopId, { price: 40000, seated: true }); check(await transfer(seated))
  check(await cancel(seated, 'bank_transfer'))
  assert.deepEqual(stockOf(seated.item), { product: 50, sku: 50 })
  check(await cash(pickup, '100000'))
  assert.deepEqual([check(await slip(pickup)).earlierPrints, check(await slip(pickup)).earlierPrints], [0, 1])

  const { shift: now } = await current(shopId)
  assert.deepEqual([now.totals.gross, now.totals.refund, now.totals.net], ['108000', '0', '108000'])
  assert.deepEqual([now.totals.transfer.gross, now.totals.transfer.refund, now.totals.transfer.net], ['40000', '40000', '0'])
  assert.equal(now.expectedCash, '608000')
  const done = check(await close(now, '608000'))
  assert.deepEqual([done.status, done.countedCash, done.difference, done.expectedCash], ['CLOSED', '608000', '0', '608000'])
  assert.ok(done.closedBy && done.closedAt >= done.openedAt)

  // So với sổ, đơn, tem và tệp xuất.
  assert.deepEqual(sql(`SELECT event_type,method,CAST(SUM(amount) AS UNSIGNED),COUNT(*) FROM yshop_store_guest_cash_ledger WHERE shift_id=${shift.id} GROUP BY 1,2 ORDER BY 1,2`),
    [['CAPTURE', 'bank_transfer', '40000', '1'], ['CAPTURE', 'cash', '108000', '2'], ['REFUND', 'bank_transfer', '40000', '1']])
  assert.deepEqual(sql(`SELECT COUNT(*),SUM(status=-2) FROM yshop_store_order WHERE shop_id=${shopId}`)[0], ['3', '1'])
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_guest_label_job WHERE shop_id=${shopId}`), 3)
  const response = await fetch(`${BASE}/admin-api${base}desk-history/export-excel?shopId=${shopId}`, { headers: { Authorization: 'Bearer ' + owner } })
  const rows = xlsxRows(Buffer.from(await response.arrayBuffer()))
  const paid = rows.filter(row => row['Giờ thu tiền'] !== '').reduce((sum, row) => sum + row['Số tiền phải trả (₫)'], 0)
  assert.deepEqual([rows.length, paid, rows.reduce((sum, row) => sum + (row['Đã hoàn (₫)'] || 0), 0)], [3, 148000, 40000])
})

test('Mỗi chi nhánh chỉ có một ca mở, hai chi nhánh không lẫn tiền', async () => {
  const [a, b] = [branch(), branch()]
  const results = await Promise.all(Array.from({ length: 5 }, () => open(a, '100000')))
  assert.deepEqual(results.map(result => result.code).sort(), [0, 409, 409, 409, 409])
  check(await open(b, '200000'))
  check(await cash(await counter(a)))
  assert.deepEqual([(await current(a)).shift.expectedCash, (await current(b)).shift.expectedCash], ['144000', '200000'])
})

test('Thu chi khác có lý do, bấm lại không ghi hai lần, không chi quá tiền trong két', async () => {
  const shift = check(await open(branch(), '100000')); const requestId = uid()
  const once = check(await move(shift, 'OUT', '30000', 'Mua đá', requestId))
  assert.equal(once.expectedCash, '70000')
  assert.deepEqual(check(await move(shift, 'OUT', '30000', ' Mua đá ', requestId)).movements.length, 1)
  check(await move(shift, 'OUT', '31000', 'Mua đá', requestId), 409)
  check(await move(shift, 'OUT', '70001', 'Mua sữa'), 409)
  for (const [amount, reason] of [['0', 'x'], ['-1', 'x'], ['1000', '  '], ['1000', 'a\nb']]) check(await move(shift, 'IN', amount, reason), 400)
  const after = check(await move(shift, 'IN', '50000', 'Thêm tiền lẻ'))
  assert.deepEqual([after.otherIn, after.otherOut, after.expectedCash], ['50000', '30000', '120000'])
  assert.deepEqual(after.movements.map(item => [item.direction, item.amount, item.reason, !!item.actor]), [['OUT', '30000', 'Mua đá', true], ['IN', '50000', 'Thêm tiền lẻ', true]])
})

test('Chênh lệch phải có lý do, số chốt giữ nguyên về sau và gửi lại không lỗi', async () => {
  const shopId = branch(); check(await open(shopId, '100000')); const order = await counter(shopId); check(await cash(order))
  const { shift } = await current(shopId)
  check(await close(shift, '140000'), 400)
  const done = check(await close(shift, '140000', { note: 'Thối nhầm' }))
  assert.deepEqual([done.difference, done.note], ['-4000', 'Thối nhầm'])
  assert.deepEqual(check(await close(shift, '140000', { note: 'Thối nhầm' })), done, 'gửi lại sau khi mất phản hồi')
  check(await close(shift, '144000'), 409)
  check(await move(shift, 'IN', '1000', 'Trễ'), 409)

  // Hoàn tiền sau khi đóng ca: không sửa ca cũ, vào ca mới khi đã mở.
  const next = check(await open(shopId, '140000'))
  check(await cancel(order, 'cash'))
  assert.equal((await current(shopId)).shift.expectedCash, '96000')
  assert.deepEqual((await history(shopId)).list, [done])
  assert.equal(num(`SELECT shift_id FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id} AND event_type='REFUND'`), next.id)
  assert.equal((await current(shopId)).lastClose.countedCash, '140000')
})

test('Không chốt được trên số liệu cũ khi vừa có khoản thu mới', async () => {
  const shopId = branch(); const shift = check(await open(shopId, '0'))
  check(await cash(await counter(shopId)))
  check(await close(shift, '0'), 409)
  assert.equal((await current(shopId)).shift.status, 'OPEN')
})

for (const round of [1, 2, 3]) test(`Thu tiền đúng lúc đóng ca, lượt ${round}: mọi khoản hoặc nằm trong số chốt, hoặc nằm ngoài ca`, async () => {
  const shopId = branch(); check(await open(shopId, '10000')); const orders = []
  for (let i = 0; i < 12; i++) orders.push(await counter(shopId, { price: 1000 }))
  const closing = (async () => {
    for (let i = 0; i < 200; i++) {
      const { shift } = await current(shopId); const result = await close(shift, shift.expectedCash)
      if (result.code === 0) return result.data
      check(result, 409)
    }
  })()
  const captured = await Promise.all(orders.map(async (order, i) => { await new Promise(done => setTimeout(done, i * 25)); return cash(order) }))
  captured.forEach(result => check(result)); const done = await closing
  const inside = num(`SELECT COALESCE(SUM(amount),0) FROM yshop_store_guest_cash_ledger WHERE shift_id=${done.id}`)
  const outside = num(`SELECT COALESCE(SUM(amount),0) FROM yshop_store_guest_cash_ledger WHERE shop_id=${shopId} AND shift_id IS NULL`)
  assert.equal(Number(done.expectedCash), 10000 + inside)
  assert.equal(inside + outside, 12000)
  assert.equal(Number((await current(shopId)).outside.net), outside)
})

test('Không mở ca vẫn thu được tiền, khoản đó được báo riêng', async () => {
  const shopId = branch(); const order = await counter(shopId); check(await cash(order)); const unpaid = await counter(shopId)
  const waiting = await counter(shopId); check(await transfer(waiting)); check(await cancel(waiting))
  const state = await current(shopId)
  assert.deepEqual([state.shift, state.lastClose, state.outside, state.unpaidOrders, state.awaitingRefunds], [null, null, { entries: 1, net: '44000' }, 1, 1])
  assert.ok(unpaid.id)
})

test('Phiếu lấy dữ liệu lúc bán, phân biệt tạm tính, đã thu, đã hủy và bản in lại', async () => {
  const shopId = branch(); const order = await counter(shopId, { quantity: 2, note: 'Ít đá' })
  const draft = check(await slip(order))
  assert.deepEqual([draft.kind, draft.earlierPrints, draft.paymentMethod, draft.paidAt, draft.tendered], ['PROVISIONAL', 0, null, null, null])
  const lines = [{ name: order.item.title, options: ['M'], note: 'Ít đá', quantity: 2, unitPrice: '44000', lineTotal: '88000' }]
  assert.deepEqual([draft.items, draft.total, draft.place, draft.numberId], [lines, '88000', 'Mang đi', order.numberId])
  assert.equal(check(await slip(order)).earlierPrints, 1)

  check(await cash(order, '100000'))
  sql(`UPDATE yshop_store_product SET store_name='Tên mới',price=99000 WHERE id=${order.item.id}; UPDATE yshop_store_product_attr_value SET price=99000 WHERE product_id=${order.item.id}`)
  const before = sql(`SELECT * FROM yshop_store_order WHERE id=${order.id}`)
  const paid = check(await slip(order))
  assert.deepEqual([paid.kind, paid.earlierPrints, paid.paymentStatus, paid.paymentMethod, paid.tendered, paid.change], ['PAID', 0, 'PAID', 'cash', '100000', '12000'])
  assert.deepEqual([paid.items, paid.total], [lines, '88000']); assert.ok(paid.paidAt && paid.cashier)
  const copies = await Promise.all(Array.from({ length: 4 }, () => slip(order)))
  assert.deepEqual(copies.map(result => check(result).earlierPrints).sort(), [1, 2, 3, 4])
  assert.deepEqual(sql(`SELECT * FROM yshop_store_order WHERE id=${order.id}`), before, 'in không đổi đơn')
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id}`), 1)

  check(await cancel(order, 'cash'))
  const canceled = check(await slip(order))
  assert.deepEqual([canceled.kind, canceled.paymentStatus, canceled.earlierPrints], ['CANCELED', 'REFUNDED', 0])
})

test('Chỉ người được thu tiền ở đúng chi nhánh mới mở ca, chốt ca và in phiếu', async () => {
  const shopId = branch(); const shift = check(await open(shopId, '0')); const order = await counter(shopId)
  const elsewhere = manager({ roleId: 91001, shop: branch() })
  for (const token of [barista, elsewhere]) {
    check(await open(shopId, '0', token), 403); check(await close(shift, '0', {}, token), 403); check(await slip(order, token), 403)
    check(await admin('GET', `${base}cash-shift/current?shopId=${shopId}`, { token }), 403)
    check(await admin('GET', `${base}cash-shift/history?shopId=${shopId}&pageNo=1&pageSize=1`, { token }), 403)
  }
  check(await post('cash-shift/close', { shiftId: shift.id, countedCash: '0', expectedCash: '0' }, elsewhere), 404)
  assert.equal(one(`SELECT open_marker FROM yshop_store_cash_shift WHERE id=${shift.id}`), '1')
})
