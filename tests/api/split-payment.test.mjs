// Tách tiền theo món và số ly (BAN-03). Cần YSHOP_SPLIT_PAYMENT_SHOP_IDS gồm 91001 và 99000081 đến 99000088.
import test, { after } from 'node:test'
import assert from 'node:assert/strict'
import { BASE, SHOP, admin, app, staff, manager, product, table, tableOrder, sql, one, num, uid, stockOf, vietQrWebhook, xlsxRows } from './lib.mjs'
import { partOf, pickedLines } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/split/split.mjs'
import { requestIds } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/tables/tableMap.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const base = '/order/store-order/'
const VOUCHER = 'VND06TEST' // Giảm 12,51% ở chi nhánh mẫu
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const get = async (path, query, token = owner) => admin('GET', `${base}${path}?${new URLSearchParams(query)}`, { token })
const post = (path, body, token = owner) => admin('POST', base + path, { token, body })
const act = (order, action, body, token = owner) => admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: order.shopId, ...body } })
const cash = (order, amount, tendered) => act(order, 'cash', { amount, tendered })
const transfer = (order, amount) => act(order, 'transfer', { amount })
/** Đơn thu dở phải gửi kèm số đã thu mà nhân viên đang thấy. */
const cancel = (order, expectedPaymentStatus, refundMethod, { preparation = 'PENDING', collected } = {}) =>
  act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus, expectedCollected: collected ?? (expectedPaymentStatus === 'PARTIALLY_PAID'
    ? one(`SELECT collected_price FROM yshop_store_order WHERE id=${order.id}`) : undefined), expectedPreparationStatus: preparation, refundMethod })
const refund = (order, amount, refundMethod) => act(order, 'refund', { amount, refundMethod })
const detail = async (order, token) => check(await get('split-payment', { id: order.id, shopId: order.shopId }, token))
const wait = ms => new Promise(done => setTimeout(done, ms))
const row = async (order, path = 'guest-history') =>
  check(await get(path, { shopId: order.shopId, ...(order.at ? { tableId: order.at.id } : {}), pageNo: 1, pageSize: 100 })).list.find(item => item.id === order.id)
const receipt = async order => check(await app('POST', '/store/table/orders/receipt', { body: { orderId: order.orderId, requestId: order.requestId } }))
const slip = async order => check(await post('order-slip/print', { id: order.id, shopId: order.shopId }))
const holding = async (at, shopId = SHOP) => { const { table: t } = check(await get('desk-tables/detail', { shopId, tableId: at.id })); return [t.state, t.unpaidOrders, t.due] }

/** `cups` là số ly khách này trả ở từng dòng, theo thứ tự dòng. Số tiền tính như màn hình tính. */
function request(view, cups, { method = 'cash', tendered, requestId = uid(), amount, lines } = {}) {
  const picked = Object.fromEntries(view.lines.map((line, index) => [line.id, cups[index] ?? 0]))
  return { lines: lines ?? pickedLines(view, picked), amount: amount ?? partOf(view, picked).amount, collected: view.collected, tendered, method, requestId }
}
const send = (order, body, token = owner) => post('split-payment/collect', { id: order.id, shopId: order.shopId, ...body }, token)
const split = async (order, cups, options = {}, token) => send(order, request(await detail(order), cups, options), token)
const ledger = order => sql(`SELECT event_type,event_key,method,CAST(amount AS UNSIGNED) FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id} ORDER BY id`)
const net = order => num(`SELECT COALESCE(SUM(IF(event_type='CAPTURE',amount,-amount)),0) FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id}`)

const seen = new Set()
/** Mọi điều phải luôn đúng với một đơn đã tách tiền, dù đang thu dở, đã đủ hay đã hủy. */
function broken(ids) {
  return sql(`SELECT o.id, o.pay_price, o.collected_price, l.captured, p.collected, o.paid, o.status, o.refund_status, l.refunded, o.refund_price, l.captures, p.parts
    FROM yshop_store_order o
    JOIN (SELECT order_id, SUM(IF(event_type='CAPTURE',amount,0)) captured, SUM(IF(event_type='REFUND',amount,0)) refunded, SUM(event_type='CAPTURE') captures
          FROM yshop_store_guest_cash_ledger GROUP BY order_id) l ON l.order_id=o.id
    JOIN (SELECT order_id, SUM(amount) collected, COUNT(*) parts, SUM(items_amount-discount<>amount) uneven FROM yshop_store_order_payment GROUP BY order_id) p ON p.order_id=o.id
    WHERE o.id IN (${ids}) AND NOT (o.collected_price=l.captured AND l.captured=p.collected AND l.captures=p.parts AND p.uneven=0
      AND o.collected_price<=o.pay_price AND (o.paid=1)=(o.collected_price=o.pay_price) AND (o.pay_time IS NOT NULL)=(o.paid=1)
      AND l.refunded=o.refund_price AND l.refunded=IF(o.refund_status=2,l.captured,0) AND (o.refund_status>0)=(o.status=-2)
      AND NOT EXISTS (SELECT 1 FROM yshop_store_order_cart_info i WHERE i.oid=o.id
        AND i.number<(SELECT COALESCE(SUM(x.quantity),0) FROM yshop_store_order_payment_item x WHERE x.line_id=i.id))
      AND (o.paid=0 OR o.pay_type=(SELECT IF(COUNT(DISTINCT m.method)=1,MAX(m.method),'mixed') FROM yshop_store_order_payment m WHERE m.order_id=o.id)))`)
}
const audit = order => { assert.deepEqual(broken([order.id]), [], 'sổ, lần thu và đơn phải khớp nhau'); return net(order) }
after(() => { if (seen.size) assert.deepEqual(broken([...seen]), []) })

/** Đơn khách quét QR. `lines` là [giá, số ly]. */
async function qr(lines = [[30000, 3]], { voucher, at = table() } = {}) {
  const items = lines.map(([price, quantity]) => ({ item: product({ price }), quantity }))
  const subtotal = lines.reduce((sum, [price, quantity]) => sum + price * quantity, 0)
  const total = subtotal - (voucher ? Math.round(subtotal * 1251 / 10000) : 0)
  const order = await tableOrder({ items, at, total, ...(voucher ? { voucherCode: VOUCHER } : {}) }); check(order); seen.add(order.id)
  return { ...order, shopId: SHOP, items: items.map(({ item }) => item) }
}
async function counter(lines = [[44000, 2]], { at } = {}) {
  const items = lines.map(([price, quantity]) => ({ item: product({ price }), quantity }))
  const order = check(await post('counter-create', { shopId: SHOP, serviceMode: at ? 'DINE_IN' : 'PICKUP', tableId: at?.id, requestId: uid(),
    items: items.map(({ item, quantity }) => ({ productId: item.id, sku: item.sku, quantity })),
    expectedTotal: String(lines.reduce((sum, [price, quantity]) => sum + price * quantity, 0)) }, cashier)); seen.add(order.id)
  return { ...order, at, items: items.map(({ item }) => item) }
}
/** Chi nhánh có mã cố định, vì cờ tách tiền ghi theo mã. Dọn dữ liệu của lần chạy trước để lặp lại được. */
function branch(id) {
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${id},'QA tách tiền ${id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,1,'' FROM yshop_store_shop WHERE id=${SHOP}
    ON DUPLICATE KEY UPDATE status=1;
    UPDATE yshop_store_order SET shop_id=1 WHERE shop_id=${id}; UPDATE yshop_store_guest_cash_ledger SET shop_id=1 WHERE shop_id=${id};
    DELETE FROM yshop_store_cash_shift WHERE shop_id=${id}`)
  return id
}
/** Chỉ chi nhánh mẫu nhận đơn, nên đặt ở đó rồi đưa đơn, bàn và khoản đã thu sang chi nhánh riêng của test. */
function relocate(shopId, ...orders) {
  for (const order of orders) {
    sql(`UPDATE yshop_store_order SET shop_id=${shopId} WHERE id=${order.id}; UPDATE yshop_store_guest_cash_ledger SET shop_id=${shopId} WHERE order_id=${order.id};
      UPDATE yshop_store_product SET shop_id=${shopId} WHERE id IN (${order.items.map(item => item.id)}); UPDATE yshop_store_table SET shop_id=${shopId} WHERE id=${order.at?.id ?? 0}`)
    order.shopId = shopId
  }
}

test('Chia đều đơn có giảm giá lẻ đồng: từng phần cộng lại đúng số phải trả', async () => {
  const order = await qr([[33335, 3]], { voucher: true }) // 100.005 giảm 12.511, còn 87.494
  const start = await detail(order)
  assert.deepEqual([start.subtotal, start.discount, start.total, start.collected, start.remaining, start.paymentStatus, start.splittable], ['100005', '12511', '87494', '0', '87494', 'UNPAID', true])
  const parts = []
  for (const [collected, remaining, status] of [['29165', '58329', 'PARTIALLY_PAID'], ['58329', '29165', 'PARTIALLY_PAID'], ['87494', '0', 'PAID']]) {
    const paid = check(await split(order, [1], { tendered: '50000' }))
    assert.deepEqual([paid.collected, paid.remaining, paid.paymentStatus], [collected, remaining, status])
    assert.equal(Number(paid.payment.change), 50000 - Number(paid.payment.amount))
    parts.push(Number(paid.payment.amount)); audit(order)
  }
  assert.deepEqual(parts, [29165, 29164, 29165])
  assert.deepEqual(ledger(order), [['CAPTURE', 'capture:1', 'cash', '29165'], ['CAPTURE', 'capture:2', 'cash', '29164'], ['CAPTURE', 'capture:3', 'cash', '29165']])
  assert.deepEqual(sql(`SELECT paid,pay_type,collected_price,pay_time IS NOT NULL FROM yshop_store_order WHERE id=${order.id}`), [['1', 'cash', '87494', '1']])
  check(await split(order, [1], { lines: [{ lineId: start.lines[0].id, quantity: 1 }], amount: '29165' }), 409)
})

test('Chia lệch nhiều món, nhiều phương thức, thứ tự bất kỳ: màn hình và máy chủ tính cùng số tiền', async () => {
  // Chuỗi giả ngẫu nhiên cố định để lỗi lặp lại được.
  let state = 20261228; const random = n => { state = (state * 1103515245 + 12345) % 2147483648; return state % n }
  for (let round = 0; round < 6; round++) {
    const lines = Array.from({ length: 2 + random(3) }, () => [10001 + random(60000), 1 + random(4)])
    const order = await qr(lines, { voucher: round % 3 !== 0 }); const methods = new Set()
    for (;;) {
      const view = await detail(order); if (view.remaining === '0') break
      const cups = view.lines.map(line => random(line.quantity - line.paidQuantity + 1))
      if (!cups.some(Boolean)) continue
      const method = random(2) ? 'cash' : 'bank_transfer'; methods.add(method)
      const paid = check(await send(order, request(view, cups, { method })))
      assert.equal(paid.remaining, partOf(view, Object.fromEntries(view.lines.map((line, i) => [line.id, cups[i]]))).remaining)
      assert.equal(Number(paid.collected) + Number(paid.remaining), Number(order.total))
    }
    assert.equal(audit(order), Number(order.total))
    assert.equal(one(`SELECT pay_type FROM yshop_store_order WHERE id=${order.id}`), methods.size > 1 ? 'mixed' : [...methods][0])
  }
})

test('Thu một phần rồi nút thu tiền thường thu đúng phần còn lại, gửi lại nhận kết quả cũ', async () => {
  const order = await qr([[30000, 2], [25000, 1]]); check(await split(order, [1, 0], { method: 'bank_transfer', tendered: '99000' }))
  assert.deepEqual(sql(`SELECT paid,pay_type,pay_time FROM yshop_store_order WHERE id=${order.id}`), [['0', 'mixed', 'NULL']])
  const refused = await cash(order, order.total); check(refused, 409); assert.match(refused.msg, /còn phải thu 55000 ₫/)
  const done = check(await cash(order, '55000', '100000'))
  assert.deepEqual([done.amount, done.tendered, done.change, done.paymentStatus, done.paymentMethod], ['55000', '100000', '45000', 'PAID', 'cash'])
  assert.deepEqual(check(await cash(order, '55000', '100000')), done)
  check(await transfer(order, '55000'), 409); check(await cash(order, order.total), 409)
  const { payments, lines, splittable } = await detail(order)
  assert.deepEqual(payments.map(item => [item.seq, item.paymentMethod, item.amount, item.tendered, item.change, !!item.cashier]), [[1, 'bank_transfer', '30000', null, null, true], [2, 'cash', '55000', '100000', '45000', true]])
  assert.deepEqual([payments[1].items.map(item => item.quantity), lines.map(line => line.paidQuantity), splittable], [[1, 1], [2, 1], false])
  assert.equal(audit(order), 85000)
})

test('Đơn thu một lần giữ nguyên bút toán và nội dung API', async () => {
  const order = await qr(); check(await cash(order, order.total))
  assert.deepEqual(ledger(order), [['CAPTURE', 'capture', 'cash', '90000']])
  assert.equal(one(`SELECT collected_price FROM yshop_store_order WHERE id=${order.id}`), 'NULL')
  for (const view of [await row(order), await slip(order), await receipt(order)]) for (const key of ['collected', 'remaining', 'collectedBy', 'payments']) assert.ok(!(key in view), key)
  const view = await detail(order)
  assert.deepEqual([view.collected, view.remaining, view.payments, view.splittable, view.paymentStatus], ['90000', '0', [], false, 'PAID'])
})

test('Từ chối: quá số ly, món của đơn khác, sai số tiền, thiếu tiền khách đưa, dữ liệu sai', async () => {
  const order = await qr([[30000, 2], [25000, 1]]); const other = await qr(); const view = await detail(order)
  const [a, b] = view.lines.map(line => line.id); const foreign = (await detail(other)).lines[0].id
  const ask = (lines, amount, extra) => send(order, request(view, [], { lines, amount, ...extra }))
  const over = await ask([{ lineId: a, quantity: 3 }], '90000'); check(over, 409); assert.match(over.msg, /chỉ còn 2 ly chưa trả/)
  check(await ask([{ lineId: a, quantity: 2 }, { lineId: a, quantity: 1 }], '90000'), 409)
  check(await ask([{ lineId: foreign, quantity: 1 }], '30000'), 400)
  for (const amount of ['29999', '30001', '0']) check(await ask([{ lineId: a, quantity: 1 }], amount), 409)
  check(await ask([{ lineId: a, quantity: 1 }], '30000', { tendered: '29999' }), 400)
  for (const lines of [[], [{ lineId: a, quantity: 0 }], [{ lineId: a, quantity: -1 }], [{ lineId: a }], [{ quantity: 1 }], [null]]) check(await ask(lines, '30000'), 400)
  for (const extra of [{ method: 'vietqr_simulated' }, { method: 'mixed' }, { requestId: 'ngan' }, { amount: '1e4' }]) check(await ask([{ lineId: a, quantity: 1 }], extra.amount ?? '30000', extra), 400)
  assert.deepEqual(ledger(order), [])
  check(await ask([{ lineId: a, quantity: 1 }, { lineId: b, quantity: 1 }], '55000')); check(await ask([{ lineId: b, quantity: 1 }], '25000'), 409)
  assert.equal(audit(order), 55000)
  const free = await qr([[30000, 1], [0, 1]]); check(await split(free, [0, 1]), 400)
  check(await split(free, [1, 0])); assert.equal(audit(free), 30000)
})

test('Gửi lặp cùng lúc chỉ ghi một lần, gửi lại về sau vẫn ra kết quả của lần đầu', async () => {
  const order = await qr([[30000, 4]]); const body = request(await detail(order), [1], { tendered: '50000' })
  const results = await Promise.all(Array.from({ length: 6 }, () => send(order, body)))
  results.forEach(result => assert.deepEqual(check(result), results[0].data)); assert.equal(ledger(order).length, 1)
  check(await send(order, { ...body, tendered: '60000' }), 409); check(await send(order, { ...body, lines: [{ ...body.lines[0], quantity: 2 }], amount: '60000' }), 409)
  check(await split(order, [1])); check(await cash(order, '60000')); assert.deepEqual(check(await send(order, body)), results[0].data)
  check(await cancel(order, 'PAID', 'cash')); assert.deepEqual(check(await send(order, body)), results[0].data)
  assert.equal(audit(order), 0)
})

test('Nhiều người cùng thu các ly trùng nhau chỉ một người được nhận', async () => {
  for (let round = 0; round < 3; round++) {
    const order = await qr([[30000, 2], [25000, 1]]); const view = await detail(order)
    const results = await Promise.all(Array.from({ length: 6 }, (_, i) => send(order, request(view, i % 2 ? [2, 0] : [1, 1], { method: i % 3 ? 'cash' : 'bank_transfer' }))))
    assert.deepEqual(results.map(result => result.code).sort(), [0, 409, 409, 409, 409, 409])
    assert.equal(ledger(order).length, 1); audit(order)
  }
})

test('Nhiều người thu các phần khác nhau cùng lúc: một người được ghi, người sau tải lại đơn rồi thu tiếp', async () => {
  const order = await qr([[30000, 1], [25000, 1], [20000, 1]]); const view = await detail(order)
  const results = await Promise.all([[1], [0, 1], [0, 0, 1]].map((cups, i) => send(order, request(view, cups, { method: i ? 'cash' : 'bank_transfer' }))))
  assert.deepEqual(results.map(result => result.code).sort(), [0, 409, 409])
  for (const [index, result] of results.entries()) if (result.code) check(await split(order, [0, 0, 0].with(index, 1), { method: index ? 'cash' : 'bank_transfer' }))
  assert.equal(audit(order), 75000)
  assert.deepEqual(sql(`SELECT paid,pay_type FROM yshop_store_order WHERE id=${order.id}`), [['1', 'mixed']])
})

test('Thu một phần cùng lúc thu trọn đơn: chỉ một bên được nhận', async () => {
  for (let round = 0; round < 8; round++) {
    const order = await qr(); const view = await detail(order)
    const [part, whole] = await Promise.all([wait(round % 3 * 3).then(() => send(order, request(view, [1]))), wait(round % 2 * 3).then(() => cash(order, order.total))])
    assert.deepEqual([part.code, whole.code].sort(), [0, 409])
    assert.deepEqual(ledger(order), [part.code === 0 ? ['CAPTURE', 'capture:1', 'cash', '30000'] : ['CAPTURE', 'capture', 'cash', '90000']])
  }
})

test('Thu phần còn lại cùng lúc tách thêm: tổng không vượt tiền của đơn', async () => {
  for (let round = 0; round < 6; round++) {
    const order = await qr(); check(await split(order, [1])); const view = await detail(order)
    const [part, rest] = await Promise.all([send(order, request(view, [1], { method: 'bank_transfer' })), wait(round % 3 * 2).then(() => cash(order, '60000'))])
    assert.deepEqual([part.code, rest.code].sort(), [0, 409]); assert.equal(audit(order), part.code === 0 ? 60000 : 90000)
  }
})

test('Thu một phần cùng lúc hủy đơn: hoặc hủy khi chưa thu, hoặc giữ đơn đã thu một phần', async () => {
  for (let round = 0; round < 8; round++) {
    const order = await qr(); const view = await detail(order)
    const [part, canceled] = await Promise.all([wait(round % 3 * 3).then(() => send(order, request(view, [1]))), wait(round % 2 * 3).then(() => cancel(order, 'UNPAID'))])
    assert.deepEqual([part.code, canceled.code].sort(), [0, 409])
    assert.equal(net(order), part.code === 0 ? 30000 : 0)
    if (part.code === 0) {
      // Phần thứ hai ghi trước thì lệnh hủy bị từ chối: nhân viên mới trả khách 30.000, sổ không được ghi hoàn 60.000.
      const second = request(await detail(order), [1])
      const [more, refunded] = await Promise.all([send(order, second), cancel(order, 'PARTIALLY_PAID', 'cash', { collected: '30000' })])
      assert.deepEqual([more.code, refunded.code].sort(), [0, 409]); assert.equal(audit(order), more.code === 0 ? 60000 : 0)
    }
  }
})

test('Thu một phần cùng lúc thu chung cả bàn: cả nhóm được ghi, hoặc không đơn nào', async () => {
  for (let round = 0; round < 8; round++) {
    const at = table(); const [a, b] = [await qr([[30000, 3]], { at }), await qr([[20000, 1]], { at })]; const view = await detail(a)
    const [part, group] = await Promise.all([send(a, request(view, [1], { method: 'bank_transfer' })), wait(round % 4 * 3).then(() =>
      post('desk-tables/collect', { shopId: SHOP, tableId: at.id, orderIds: [a.id, b.id], amount: '110000', method: 'cash', requestId: uid() }))])
    assert.deepEqual([part.code, group.code].sort(), [0, 409])
    assert.deepEqual([net(a), net(b)], group.code === 0 ? [90000, 20000] : [30000, 0])
  }
})

test('Sơ đồ bàn, danh sách, phiếu, biên nhận và thu chung đều theo số còn lại', async () => {
  const at = table(); const [a, b] = [await qr([[30000, 3]], { at, voucher: true }), await qr([[20000, 1]], { at })]
  const before = await receipt(a); check(await split(a, [1], { tendered: '30000' })) // 90.000 giảm 11.259, còn 78.741
  assert.deepEqual(await holding(at), ['SERVING', 2, '72494'])
  for (const path of ['guest-unpaid', 'guest-history', 'guest-queue']) {
    const view = await row(a, path)
    assert.deepEqual([view.total, view.collected, view.remaining, view.paymentStatus, view.paymentMethod, view.collectedBy], ['78741', '26247', '52494', 'PARTIALLY_PAID', 'cash', [{ method: 'cash', amount: '26247' }]], path)
  }
  const printed = await slip(a)
  assert.deepEqual([printed.kind, printed.paymentStatus, printed.collected, printed.remaining, printed.payments.length, printed.payments[0].change, printed.earlierPrints], ['PARTIAL', 'PARTIALLY_PAID', '26247', '52494', 1, '3753', 0])
  assert.deepEqual(await receipt(a), { ...before, paymentStatus: 'PARTIALLY_PAID', remaining: '52494' })
  for (const order of [a, b]) for (const preparationStatus of ['PREPARING', 'READY', 'COMPLETED']) check(await act(order, 'prepare', { preparationStatus }))
  assert.deepEqual(await holding(at), ['UNPAID', 2, '72494'])
  check(await post('desk-tables/clear', { shopId: SHOP, tableId: at.id, seenOrderIds: [a.id, b.id] }), 409)

  const group = (amount, tendered, requestId = uid()) => post('desk-tables/collect', { shopId: SHOP, tableId: at.id, orderIds: [a.id, b.id], amount, tendered, method: 'cash', requestId })
  check(await group('98741'), 409); const requestId = uid(); const paid = check(await group('72494', '80000', requestId))
  assert.deepEqual([paid.amount, paid.change, paid.orders], ['72494', '7506', [{ orderId: a.id, amount: '52494' }, { orderId: b.id, amount: '20000' }]])
  assert.deepEqual(check(await group('72494', '80000', requestId)), paid)
  assert.deepEqual([await holding(at), audit(a), net(b)], [['AWAITING_CLEAR', 0, '0'], 78741, 20000])
  assert.deepEqual([(await receipt(a)).paymentStatus, 'remaining' in (await receipt(a))], ['PAID', false])
  const final = await slip(a); assert.deepEqual([final.kind, final.remaining, final.paymentMethod, final.payments.length], ['PAID', '0', 'cash', 2])
})

for (const [name, method, expected] of [
  ['một lần bằng tiền mặt', 'cash', [['refund', 'cash', '55000']]],
  ['một lần bằng chuyển khoản', 'bank_transfer', [['refund', 'bank_transfer', '55000']]],
  ['theo đúng cách từng người đã trả', 'as_paid', [['refund:1', 'cash', '30000'], ['refund:2', 'bank_transfer', '25000']]],
]) test('Hủy khi thu dở, hoàn ' + name, async () => {
  const make = async () => { const order = await qr([[30000, 2], [25000, 1]]); check(await split(order, [1, 0])); check(await split(order, [0, 1], { method: 'bank_transfer' })); return order }
  const refunds = order => ledger(order).filter(([type]) => type === 'REFUND').map(([, ...rest]) => rest)
  const now = await make()
  check(await cancel(now, 'UNPAID', method), 409); check(await cancel(now, 'PAID', method), 409)
  check(await cancel(now, 'PARTIALLY_PAID', method, { collected: '30000' }), 409)
  check(await act(now, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus: 'PARTIALLY_PAID', expectedPreparationStatus: 'PENDING', refundMethod: method }), 409)
  const done = check(await cancel(now, 'PARTIALLY_PAID', method))
  assert.deepEqual([done.paymentStatus, done.refundedAmount, done.refundMethod, done.restocked, !!done.refundedAt], ['REFUNDED', '55000', method === 'as_paid' ? 'mixed' : method, true, true])
  assert.deepEqual([refunds(now), audit(now)], [expected, 0]); assert.deepEqual(stockOf(now.items[0]), { product: 50, sku: 50 })
  assert.deepEqual(check(await cancel(now, 'PARTIALLY_PAID', method)), done)
  check(await cash(now, '30000'), 409); check(await split(now, [1, 0]), 409)

  const later = await make(); const waiting = check(await cancel(later, 'PARTIALLY_PAID'))
  assert.deepEqual([waiting.paymentStatus, waiting.refundedAmount, waiting.refundMethod, net(later)], ['REFUND_REVIEW', '0', null, 55000])
  const view = await row(later); assert.deepEqual([view.paymentStatus, view.collected, view.preparationStatus], ['REFUND_REVIEW', '55000', 'CANCELED'])
  check(await refund(later, later.total, method), 409); check(await refund(later, '54999', method), 409)
  const paidBack = check(await refund(later, '55000', method)); assert.deepEqual(check(await refund(later, '55000', method)), paidBack)
  check(await refund(later, '55000', method === 'cash' ? 'bank_transfer' : 'cash'), 409)
  assert.deepEqual([paidBack.paymentStatus, paidBack.refundedAmount, refunds(later), audit(later)], ['REFUNDED', '55000', expected, 0])
  assert.equal((await slip(later)).kind, 'CANCELED')
})

test('Hủy đơn đã thu đủ bằng nhiều lần hoàn đúng tổng đã thu', async () => {
  const order = await qr([[33335, 3]], { voucher: true }); check(await split(order, [1])); check(await split(order, [1], { method: 'bank_transfer' })); check(await cash(order, '29165'))
  check(await cancel(order, 'PARTIALLY_PAID', 'as_paid'), 409)
  const done = check(await cancel(order, 'PAID', 'as_paid')); assert.deepEqual([done.refundedAmount, done.refundMethod], ['87494', 'mixed'])
  assert.deepEqual(ledger(order).slice(3), [['REFUND', 'refund:1', 'cash', '29165'], ['REFUND', 'refund:2', 'bank_transfer', '29164'], ['REFUND', 'refund:3', 'cash', '29165']])
  assert.equal(audit(order), 0)
  const plain = await qr(); check(await transfer(plain, plain.total)); check(await cancel(plain, 'PAID', 'as_paid'))
  assert.deepEqual(ledger(plain)[1], ['REFUND', 'refund', 'bank_transfer', '90000'], 'đơn thu một lần cũng hoàn được theo cách đã trả')
})

test('Nhiều người bấm hủy và ghi hoàn cùng lúc: tổng hoàn không vượt tổng thu', async () => {
  for (let round = 0; round < 3; round++) {
    const order = await qr(); check(await split(order, [1])); check(await split(order, [1], { method: 'bank_transfer' }))
    const cancels = await Promise.all(['cash', 'as_paid', undefined, 'bank_transfer', 'as_paid'].map(method => cancel(order, 'PARTIALLY_PAID', method)))
    cancels.forEach(result => check(result))
    const refunds = await Promise.all(['cash', 'as_paid', 'bank_transfer', 'cash', 'as_paid'].map(method => refund(order, '60000', method)))
    assert.ok(refunds.some(result => result.code === 0)); refunds.forEach(result => assert.ok([0, 409].includes(result.code), result.msg))
    assert.equal(audit(order), 0)
  }
})

test('Ca, tổng quan, Excel và sổ khớp nhau khi đơn được tách tiền', async () => {
  const shopId = branch(99000081); const at = table()
  const [mixed, partial, canceled, plain] = [await qr([[33335, 3]], { voucher: true, at }), await counter([[44000, 2]]), await qr([[30000, 2]]), await counter([[20000, 1]])]
  relocate(shopId, mixed, partial, canceled, plain)
  const shift = check(await post('cash-shift/open', { shopId, openingCash: '100000' }))
  check(await split(mixed, [1])); check(await split(mixed, [1], { method: 'bank_transfer' })); check(await split(mixed, [1], { tendered: '30000' }))
  check(await split(partial, [1], { method: 'bank_transfer' })); check(await cash(plain, plain.total))
  check(await split(canceled, [1])); check(await cancel(canceled, 'PARTIALLY_PAID'))
  const current = async () => check(await get('cash-shift/current', { shopId }))
  let state = await current()
  assert.deepEqual([state.unpaidOrders, state.awaitingRefunds, state.shift.expectedCash, state.shift.totals.captureCount], [1, 1, '208330', 4])
  check(await refund(canceled, '30000', 'cash')); state = await current()
  // Tiền mặt 29.165 + 29.165 + 20.000, chuyển khoản 29.164 + 44.000.
  assert.deepEqual([state.awaitingRefunds, state.shift.expectedCash, state.shift.totals.net, state.shift.totals.transfer.net], [0, '178330', '78330', '73164'])
  assert.deepEqual(state.shift.totals.sources.map(source => [source.source, source.cash.net, source.transfer.net]), [['QR', '58330', '29164'], ['COUNTER', '20000', '44000']])

  const inLedger = num(`SELECT SUM(IF(event_type='CAPTURE',amount,-amount)) FROM yshop_store_guest_cash_ledger WHERE shift_id=${shift.id}`)
  assert.equal(inLedger, 151494)
  const board = check(await get('dashboard', { shopId }))
  assert.equal(Number(board.revenue.at(-1).net), inLedger); assert.deepEqual([board.today.orders, board.today.cups], [2, 4], 'đơn thu dở chưa tính là đơn đã bán')
  const file = async path => xlsxRows(Buffer.from(await (await fetch(`${BASE}/admin-api${base}${path}/export-excel?shopId=${shopId}`, { headers: { Authorization: 'Bearer ' + owner } })).arrayBuffer()))
  const rows = await file('desk-history'); const sum = key => rows.reduce((total, item) => total + (item[key] || 0), 0)
  assert.equal(sum('Đã thu (₫)') - sum('Đã hoàn (₫)'), inLedger); assert.equal(sum('Còn phải thu (₫)'), 44000)
  assert.deepEqual(rows.map(item => [item['Mã đơn'], item['Trạng thái thanh toán'], item['Phương thức thanh toán'], item['Đã thu (₫)'], item['Còn phải thu (₫)'], item['Đã hoàn (₫)'], item['Giờ thu tiền'] !== '']), [
    [plain.orderId, 'Đã thanh toán', 'Tiền mặt', 20000, 0, '', true],
    [canceled.orderId, 'Đã hoàn tiền', 'Tiền mặt', 30000, '', 30000, false],
    [partial.orderId, 'Đã thu một phần', 'Chuyển khoản', 44000, 44000, '', false],
    [mixed.orderId, 'Đã thanh toán', 'Tiền mặt 58.330 ₫ + Chuyển khoản 29.164 ₫', 87494, 0, '', true]])
  assert.deepEqual((await file('guest-history')).map(item => item['Trạng thái thanh toán']), ['Đã hoàn tiền', 'Đã thanh toán'])
  check(await post('cash-shift/close', { shopId, shiftId: shift.id, countedCash: '178330', expectedCash: '178330' }))

  // Thu nốt và hủy sau khi đóng ca: ca cũ đứng yên, khoản mới nằm ngoài ca.
  check(await cash(partial, '44000')); check(await cancel(mixed, 'PAID', 'as_paid')); state = await current()
  assert.deepEqual([state.shift, state.outside], [null, { entries: 3, net: String(44000 - 58330) }])
  assert.equal(Number(check(await get('dashboard', { shopId })).revenue.at(-1).net), num(`SELECT SUM(IF(event_type='CAPTURE',amount,-amount)) FROM yshop_store_guest_cash_ledger WHERE shop_id=${shopId}`))
  ;[mixed, partial, canceled].forEach(audit)
})

for (const round of [1, 2, 3]) test(`Thu từng phần đúng lúc đóng ca, lượt ${round}: mọi phần hoặc nằm trong số chốt, hoặc nằm ngoài ca`, async () => {
  const shopId = branch(99000081 + round); const orders = []
  for (let i = 0; i < 4; i++) orders.push(await counter([[1000, 3]]))
  relocate(shopId, ...orders); check(await post('cash-shift/open', { shopId, openingCash: '10000' }))
  const closing = (async () => {
    for (let i = 0; i < 200; i++) {
      const { shift } = check(await get('cash-shift/current', { shopId }))
      const result = await post('cash-shift/close', { shopId, shiftId: shift.id, countedCash: shift.expectedCash, expectedCash: shift.expectedCash })
      if (result.code === 0) return result.data
      check(result, 409)
    }
  })()
  await Promise.all(orders.map(async (order, i) => { for (let part = 0; part < 3; part++) { await wait(i * 15); check(await split(order, [1])) } }))
  const done = await closing
  const total = where => num(`SELECT COALESCE(SUM(amount),0) FROM yshop_store_guest_cash_ledger WHERE ${where}`)
  assert.equal(Number(done.expectedCash), 10000 + total(`shift_id=${done.id}`))
  assert.equal(total(`shift_id=${done.id}`) + total(`shop_id=${shopId} AND shift_id IS NULL`), 12000); orders.forEach(audit)
})

const intent = order => app('POST', '/store/table/orders/vietqr', { body: { orderId: order.orderId, requestId: order.requestId } })
const pay = order => vietQrWebhook({ orderCode: String(order.id), linkId: 'SIM-' + order.id, reference: uid(), receiver: 'SIM-SHOP-' + SHOP, amount: order.total, currency: 'VND' })

test('Đơn đã thu một phần không tạo VietQR, giao dịch tới sau vào diện rà soát', async () => {
  const [early, late] = [await qr(), await qr()]; check(await intent(early))
  for (const order of [early, late]) { check(await split(order, [1])); check(await intent(order), 409) }
  assert.deepEqual(check(await pay(early)), { outcome: 'REVIEW', reason: 'PARTIALLY_PAID' })
  assert.deepEqual([audit(early), (await receipt(early)).paymentStatus], [30000, 'PARTIALLY_PAID'])
  const reviews = check(await get('guest-vietqr-review', { shopId: SHOP, reviewed: false, pageNo: 1, pageSize: 100 })).list
  const odd = reviews.find(item => item.orderId === early.id); assert.deepEqual([odd.reason, odd.resolvable], ['PARTIALLY_PAID', false])
  // Tiền mô phỏng không bao giờ được tính vào sổ thật.
  check(await admin('PUT', base + 'guest-vietqr-review', { token: owner, body: { id: odd.id, shopId: SHOP, action: 'APPLY', orderId: early.id, appliedAmount: '60000', returnedAmount: '30000', returnMethod: 'cash' } }), 400)
  check(await cash(early, '60000')); assert.equal(check(await pay(early)).reason, 'ALREADY_PAID')
  check(await cancel(early, 'PAID', 'cash')); assert.equal(check(await pay(early)).reason, 'ORDER_CLOSED'); assert.equal(audit(early), 0)
})

test('VietQR tới cùng lúc thu một phần: chỉ một bên được ghi', async () => {
  for (let round = 0; round < 6; round++) {
    const order = await qr(); check(await intent(order)); const view = await detail(order)
    const [part, webhook] = await Promise.all([wait(round % 3 * 2).then(() => send(order, request(view, [1]))), pay(order)])
    const settled = check(webhook).outcome === 'SETTLED'
    assert.equal(part.code === 0, !settled); assert.equal(net(order), settled ? 0 : 30000)
    const paid = sql(`SELECT paid,pay_type,IFNULL(collected_price,'-') FROM yshop_store_order WHERE id=${order.id}`)[0]
    assert.deepEqual(paid, settled ? ['1', 'vietqr_simulated', '-'] : ['0', 'mixed', '30000'])
  }
})

test('Chi nhánh chưa bật: không tách được, nhưng đơn đã thu dở vẫn thu nốt, hủy và hoàn được', async () => {
  const shops = check(await get('split-payment/shops', {}, cashier)); assert.deepEqual(shops.map(shop => shop.id), [SHOP])
  const off = product().id; branch(off); const [fresh, rest, gone] = [await qr(), await qr(), await qr()]
  const body = request(await detail(rest), [1]); const first = check(await send(rest, body)); check(await split(gone, [1]))
  relocate(off, fresh, rest, gone)
  assert.ok(!check(await get('split-payment/shops', {})).some(shop => shop.id === off))
  for (const order of [fresh, rest]) { check(await split(order, [1]), 403); assert.equal((await detail(order)).splittable, false) }
  assert.deepEqual([ledger(fresh), check(await send(rest, body))], [[], first], 'gửi lại lần thu trước khi tắt vẫn nhận kết quả cũ')
  check(await cash(rest, '60000')); check(await cancel(rest, 'PAID', 'as_paid')); check(await cancel(gone, 'PARTIALLY_PAID')); check(await refund(gone, '30000', 'cash'))
  check(await cash(fresh, fresh.total)); assert.deepEqual([audit(rest), audit(gone), net(fresh)], [0, 0, 90000])
})

test('Khác chi nhánh, pha chế và đơn giao hàng đều bị từ chối', async () => {
  const order = await qr(); const view = await detail(order); const body = request(view, [1])
  const elsewhere = manager({ roleId: 91001, shop: branch(99000085) })
  for (const token of [barista, elsewhere]) { check(await send(order, body, token), 403); check(await get('split-payment', { id: order.id, shopId: SHOP }, token), 403) }
  check(await get('split-payment/shops', {}, barista), 403)
  // Không gửi chi nhánh thì máy chủ lấy chi nhánh được giao, đơn của nơi khác coi như không có.
  check(await post('split-payment/collect', { id: order.id, ...body }, elsewhere), 404); check(await get('split-payment', { id: order.id }, elsewhere), 404)
  const item = product({ price: 35000 })
  const { orderId } = check(await app('POST', '/store/delivery/orders', { body: { shopId: SHOP, destinationId: 'vn-pilot-boundary', requestId: uid(), expectedTotal: '85000', items: [{ productId: item.id, sku: item.sku, quantity: 2 }] } }))
  const delivery = { id: num(`SELECT id FROM yshop_store_order WHERE order_id='${orderId}'`), shopId: SHOP }
  check(await get('split-payment', { id: delivery.id, shopId: SHOP }), 404); check(await send(delivery, body), 404)
  assert.deepEqual(ledger(order), []); check(await send(order, body, cashier)); assert.equal(audit(order), 30000)
})

test('Đơn thu dở vẫn pha, chuyển bàn, rồi tách tiếp ở bàn mới', async () => {
  const [from, to] = [table(), table()]; const order = await qr([[30000, 2]], { at: from }); check(await split(order, [1]))
  check(await act(order, 'prepare', { preparationStatus: 'PREPARING' }))
  check(await post('desk-tables/move', { shopId: SHOP, fromTableId: from.id, toTableId: to.id, seenOrderIds: [order.id], requestId: uid() }))
  assert.deepEqual([await holding(from), await holding(to)], [['EMPTY', 0, '0'], ['SERVING', 1, '30000']])
  check(await split(order, [1], { method: 'bank_transfer' })); assert.deepEqual(await holding(to), ['SERVING', 0, '0'])
  assert.equal(check(await cancel(order, 'PAID', 'cash', { preparation: 'PREPARING' })).restocked, false); assert.equal(audit(order), 0)
})

test('Mất phản hồi rồi thu tiếp: khách thứ hai trả cùng món vẫn được ghi, một khách không bị ghi hai lần', async () => {
  const order = await qr(); const ids = requestIds(uid); const stale = await detail(order)
  // Như hộp thoại tách tiền: mã yêu cầu sinh từ chính nội dung gửi đi.
  const press = (view, tendered) => { const { requestId, ...body } = request(view, [1], { tendered }); return send(order, { ...body, requestId: ids.for(body) }) }
  check(await press(stale, '30000')); assert.equal(net(order), 30000) // máy chủ đã ghi, màn hình không nhận được kết quả
  check(await press(stale, '30000')); assert.equal(net(order), 30000, 'gửi lại y nguyên không ghi thêm')
  const changed = await press(stale, '50000'); check(changed, 409); assert.match(changed.msg, /đã thu 30000/); assert.equal(net(order), 30000)
  check(await press(await detail(order), '30000')); assert.equal(audit(order), 60000, 'tải lại xong thì đây là khách thứ hai')
})
