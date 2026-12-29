// Hoàn tiền từng món của đơn đã thu (BAN-04). Cần YSHOP_SPLIT_PAYMENT_SHOP_IDS gồm 91001. Chi nhánh 99000089 là của riêng bộ này.
import test, { after } from 'node:test'
import assert from 'node:assert/strict'
import { BASE, SHOP, admin, app, staff, manager, product, table, tableOrder, sql, one, num, uid, stockOf, vietQrWebhook, xlsxRows } from './lib.mjs'
import { partOf, pickedLines } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/split/split.mjs'
import { pickedReturn, returnAmount } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/refund/partialRefund.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const base = '/order/store-order/'
const VOUCHER = 'VND06TEST' // Giảm 12,51% ở chi nhánh mẫu
const BRANCH = 99000089
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const get = async (path, query, token = owner) => admin('GET', `${base}${path}?${new URLSearchParams(query)}`, { token })
const post = (path, body, token = owner) => admin('POST', base + path, { token, body })
const act = (order, action, body, token = owner) => admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: order.shopId, ...body } })
const cash = (order, amount = order.total) => act(order, 'cash', { amount })
const prepare = async (order, ...states) => { for (const preparationStatus of states) check(await act(order, 'prepare', { preparationStatus })) }
const detail = async (order, token) => check(await get('partial-refund', { id: order.id, shopId: order.shopId }, token))
const row = async (order, path = 'guest-history') =>
  check(await get(path, { shopId: order.shopId, tableId: order.at.id, pageNo: 1, pageSize: 100 })).list.find(item => item.id === order.id)
const receipt = async order => check(await app('POST', '/store/table/orders/receipt', { body: { orderId: order.orderId, requestId: order.requestId } }))
const slip = async order => check(await post('order-slip/print', { id: order.id, shopId: order.shopId }))
const labels = async order => check(await get('guest-label-queue', { shopId: order.shopId, orderId: order.id, pageNo: 1, pageSize: 100 })).list
const cancel = (order, refundMethod, { refunded, preparation = 'PENDING' } = {}) => act(order, 'cancel', { reason: 'Khách đổi ý',
  expectedPaymentStatus: 'PAID', expectedRefunded: refunded, expectedPreparationStatus: preparation, refundMethod })

/** `cups` là số ly hoàn ở từng dòng của phần đang chọn. Số tiền tính như màn hình tính. */
function request(view, cups, { source = 0, method = 'cash', reason = 'Hết trân châu', requestId = uid(), ...over } = {}) {
  const from = view.sources[source]; const picked = Object.fromEntries(from.lines.map((line, index) => [line.id, cups[index] ?? 0]))
  return { paymentSeq: from.paymentSeq ?? undefined, lines: pickedReturn(from, picked), amount: returnAmount(from, picked).amount,
    refunded: view.refunded, method, reason, requestId, ...over }
}
const send = (order, body, token = owner) => post('partial-refund', { id: order.id, shopId: order.shopId, ...body }, token)
const giveBack = async (order, cups, options) => send(order, request(await detail(order), cups, options))
const pay = async (order, cups, method = 'cash') => {
  const view = check(await get('split-payment', { id: order.id, shopId: order.shopId }))
  const picked = Object.fromEntries(view.lines.map((line, index) => [line.id, cups[index] ?? 0]))
  return check(await post('split-payment/collect', { id: order.id, shopId: order.shopId, lines: pickedLines(view, picked),
    amount: partOf(view, picked).amount, collected: view.collected, method, requestId: uid() }))
}
const ledger = order => sql(`SELECT event_type,event_key,method,CAST(amount AS UNSIGNED) FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id} ORDER BY id`)

const seen = new Set()
/** Mọi điều phải luôn đúng: sổ, lần hoàn và đơn khớp nhau, không hoàn quá số đã thu hay quá số ly đã đặt. */
const broken = ids => sql(`SELECT o.id, o.pay_price, o.refund_price, l.captured, l.refunded, l.partial_refunds, r.amount, r.parts, l.parts
  FROM yshop_store_order o
  JOIN (SELECT order_id, SUM(IF(event_type='CAPTURE',amount,0)) captured, SUM(IF(event_type='REFUND',amount,0)) refunded,
               SUM(IF(event_key LIKE 'return:%',amount,0)) partial_refunds, SUM(event_key LIKE 'return:%') parts
        FROM yshop_store_guest_cash_ledger GROUP BY order_id) l ON l.order_id=o.id
  LEFT JOIN (SELECT order_id, SUM(amount) amount, COUNT(*) parts, SUM(items_amount-discount<>amount) uneven FROM yshop_store_order_refund GROUP BY order_id) r ON r.order_id=o.id
  WHERE o.id IN (${ids}) AND NOT (l.refunded=o.refund_price AND l.refunded<=l.captured AND l.partial_refunds=COALESCE(r.amount,0)
    AND l.parts=COALESCE(r.parts,0) AND COALESCE(r.uneven,0)=0 AND (o.refund_status<>2 OR l.refunded=l.captured) AND (o.refund_status>0)=(o.status=-2 AND o.paid=1)
    AND NOT EXISTS (SELECT 1 FROM yshop_store_order_cart_info i WHERE i.oid=o.id
      AND i.number<(SELECT COALESCE(SUM(x.quantity),0) FROM yshop_store_order_refund_item x WHERE x.line_id=i.id)))`)
const audit = order => { assert.deepEqual(broken([order.id]), [], 'sổ, lần hoàn và đơn phải khớp nhau')
  return num(`SELECT SUM(IF(event_type='CAPTURE',amount,-amount)) FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id}`) }
after(() => { if (seen.size) assert.deepEqual(broken([...seen]), []) })

/** Đơn khách quét QR. `lines` là [giá, số ly]. Thu tiền mặt cả đơn trừ khi `unpaid`. */
async function qr(lines = [[30000, 2], [25000, 1]], { voucher, unpaid, note } = {}) {
  const items = lines.map(([price, quantity]) => ({ item: product({ price }), quantity, note }))
  const subtotal = lines.reduce((sum, [price, quantity]) => sum + price * quantity, 0)
  const total = subtotal - (voucher ? Math.round(subtotal * 1251 / 10000) : 0)
  const placed = await tableOrder({ items, at: table(), total, ...(voucher ? { voucherCode: VOUCHER } : {}) }); check(placed); seen.add(placed.id)
  const order = { ...placed, shopId: SHOP, items: items.map(({ item }) => item) }
  if (!unpaid) check(await cash(order))
  return order
}

test('Hoàn một ly: đơn còn hiệu lực, sổ ghi đúng số, mọi màn hình thấy phần đã hoàn', async () => {
  const order = await qr(); const start = await detail(order)
  assert.deepEqual([start.refundable, start.refunded, start.sources.length, start.sources[0].paymentSeq, start.sources[0].paymentMethod, start.refunds], [true, '0', 1, null, 'cash', []])
  const done = check(await giveBack(order, [1], { method: 'bank_transfer' }))
  assert.deepEqual([done.refunded, done.restocked, done.refund.amount, done.refund.paymentMethod, done.refund.reason, done.refund.items.map(item => item.quantity)], ['30000', true, '30000', 'bank_transfer', 'Hết trân châu', [1]])
  assert.deepEqual(ledger(order), [['CAPTURE', 'capture', 'cash', '85000'], ['REFUND', 'return:1', 'bank_transfer', '30000']])
  assert.equal(audit(order), 55000)
  const listed = await row(order); assert.deepEqual([listed.paymentStatus, listed.preparationStatus, listed.total, listed.refunded], ['PAID', 'PENDING', '85000', '30000'])
  const queued = await row(order, 'guest-queue'); assert.deepEqual(queued.items.map(item => [item.quantity, item.returned]), [[2, 1], [1, undefined]])
  const seenByGuest = await receipt(order)
  assert.deepEqual([seenByGuest.paymentStatus, seenByGuest.total, seenByGuest.refunded, seenByGuest.items.map(item => item.returned)], ['PAID', '85000', '30000', [1, undefined]])
  const printed = await slip(order)
  assert.deepEqual([printed.kind, printed.total, printed.refunded, printed.refunds.map(item => [item.amount, item.paymentMethod])], ['PAID', '85000', '30000', [['30000', 'bank_transfer']]])
  const after = await detail(order); assert.deepEqual(after.sources[0].lines.map(line => [line.quantity, line.returned]), [[2, 1], [1, 0]])
  assert.equal(after.refunds.length, 1); assert.ok(after.refunds[0].cashier)
})

test('Đơn không hoàn giữ nguyên nội dung API', async () => {
  const order = await qr()
  for (const view of [await row(order), await slip(order), await receipt(order)]) for (const key of ['refunded', 'refunds']) assert.ok(!(key in view), key)
  assert.ok(!('returned' in (await receipt(order)).items[0]))
  assert.ok(!('returned' in (await row(order, 'guest-queue')).items[0]))
})

test('Giảm giá lẻ đồng: hoàn từng ly rồi hủy phần còn lại, cộng đúng số đã thu', async () => {
  const order = await qr([[33335, 3]], { voucher: true }) // 100.005 giảm 12.511, còn 87.494
  const parts = [check(await giveBack(order, [1])).refund.amount, check(await giveBack(order, [1])).refund.amount]
  assert.deepEqual(parts, ['29165', '29164'])
  const last = await giveBack(order, [1]); check(last, 409); assert.match(last.msg, /toàn bộ món còn lại/)
  check(await cancel(order, 'cash'), 409); check(await cancel(order, 'cash', { refunded: '29165' }), 409)
  const closed = check(await cancel(order, 'cash', { refunded: '58329' }))
  assert.deepEqual([closed.paymentStatus, closed.refundedAmount, closed.refundMethod, closed.restocked], ['REFUNDED', '87494', 'cash', true])
  assert.deepEqual(ledger(order).slice(1).map(entry => entry[3]), ['29165', '29164', '29165'])
  assert.equal(audit(order), 0)
  check(await giveBack(order, [1]).catch(() => ({ code: 409 })), 409)
})

test('Hủy sau khi hoàn một phần mà chưa trả tiền: chờ đúng phần còn lại', async () => {
  const order = await qr(); check(await giveBack(order, [0, 1], { method: 'cash' }))
  const waiting = check(await cancel(order, undefined, { refunded: '25000' }))
  assert.deepEqual([waiting.paymentStatus, waiting.refundedAmount, waiting.refundMethod, waiting.refundedAt], ['REFUND_REVIEW', '25000', null, null])
  assert.equal((await row(order)).refunded, '25000')
  check(await act(order, 'refund', { amount: '85000', refundMethod: 'cash' }), 409)
  check(await act(order, 'refund', { amount: '60000', refundMethod: 'as_paid' }), 409)
  const paid = check(await act(order, 'refund', { amount: '60000', refundMethod: 'bank_transfer' }))
  assert.deepEqual([paid.paymentStatus, paid.refundedAmount, paid.refundMethod], ['REFUNDED', '85000', 'bank_transfer'])
  assert.deepEqual(check(await act(order, 'refund', { amount: '60000', refundMethod: 'bank_transfer' })), paid)
  const other = await act(order, 'refund', { amount: '60000', refundMethod: 'cash' }); check(other, 409); assert.match(other.msg, /chuyển khoản/)
  assert.equal(audit(order), 0)
})

test('Đơn tách tiền: mỗi khách nhận lại đúng số mình đã trả', async () => {
  const order = await qr([[33335, 3], [25001, 2]], { voucher: true, unpaid: true })
  const first = await pay(order, [2, 0]); const second = await pay(order, [1, 1], 'bank_transfer'); await pay(order, [0, 1])
  const view = await detail(order)
  assert.deepEqual(view.sources.map(source => [source.paymentSeq, source.paymentMethod, source.lines.map(line => line.quantity)]), [[1, 'cash', [2]], [2, 'bank_transfer', [1, 1]], [3, 'cash', [1]]])
  assert.equal(check(await giveBack(order, [1, 1], { source: 1, method: 'bank_transfer' })).refund.amount, second.payment.amount)
  const one1 = Number(check(await giveBack(order, [1], { source: 0 })).refund.amount); const two1 = Number(check(await giveBack(order, [1], { source: 0 })).refund.amount)
  assert.equal(one1 + two1, Number(first.payment.amount))
  const none = request(await detail(order), [1], { source: 2 }); check(await send(order, none), 409) // ly cuối của đơn
  const live = await detail(order); const line = live.sources[0].lines[0].id
  check(await send(order, { ...none, requestId: uid(), paymentSeq: 1, lines: [{ lineId: line, quantity: 1 }] }), 409) // khách này đã nhận hết
  check(await send(order, { ...none, requestId: uid(), paymentSeq: 3, lines: [{ lineId: line, quantity: 1 }] }), 400) // ly của khách khác
  for (const paymentSeq of [undefined, 9]) check(await send(order, { ...none, requestId: uid(), paymentSeq }), 400)
  const left = Number(order.total) - Number(live.refunded)
  check(await cancel(order, 'as_paid', { refunded: live.refunded }), 409)
  check(await cancel(order, 'cash', { refunded: live.refunded })); assert.equal(ledger(order).at(-1)[3], String(left)); assert.equal(audit(order), 0)
})

test('Đơn có lần thu theo số tiền: hoàn theo cả đơn, không gán cho khách nào', async () => {
  const order = await qr([[30000, 3]], { unpaid: true }); await pay(order, [1])
  // Dựng lại đơn khách chuyển thiếu: lần thu có tiền mà không gắn với ly nào.
  sql(`DELETE FROM yshop_store_order_payment_item WHERE order_id=${order.id}`); check(await cash(order, '60000'))
  const view = await detail(order); assert.deepEqual(view.sources.map(source => [source.paymentSeq, source.amount]), [[null, '90000']])
  assert.equal(check(await giveBack(order, [2])).refund.amount, '60000'); assert.equal(audit(order), 30000)
})

test('Từ chối: chưa thu đủ, thu dở, VietQR mô phỏng, đơn đã hủy, sai số tiền, sai số ly, dữ liệu sai', async () => {
  const unpaid = await qr(undefined, { unpaid: true }); assert.deepEqual([(await detail(unpaid)).refundable, (await detail(unpaid)).sources], [false, []])
  const order = await qr(); const view = await detail(order); const [a, b] = view.sources[0].lines.map(line => line.id)
  const ask = (over, to = order) => send(to, { ...request(view, [1]), requestId: uid(), ...over })
  check(await ask({}, unpaid), 409); await pay(unpaid, [1]); check(await ask({}, unpaid), 409)
  const canceled = await qr(); check(await cancel(canceled, 'cash')); check(await ask({}, canceled), 409)
  const over = await ask({ lines: [{ lineId: a, quantity: 3 }], amount: '90000' }); check(over, 409); assert.match(over.msg, /chỉ còn 2 ly/)
  check(await ask({ lines: [{ lineId: a, quantity: 2 }, { lineId: a, quantity: 1 }], amount: '90000' }), 409)
  check(await ask({ lines: [{ lineId: (await detail(await qr())).sources[0].lines[0].id, quantity: 1 }] }), 400)
  check(await ask({ lines: [{ lineId: a, quantity: 2 }, { lineId: b, quantity: 1 }], amount: '85000' }), 409)
  for (const amount of ['29999', '30001', '0', '85000']) check(await ask({ amount }), 409)
  for (const bad of [{ lines: [] }, { lines: [null] }, { lines: [{ lineId: a, quantity: 0 }] }, { lines: [{ lineId: a, quantity: -1 }] }, { method: 'as_paid' }, { method: 'mixed' },
    { reason: '   ' }, { reason: 'a\u0007b' }, { reason: 'x'.repeat(256) }, { amount: '1e4' }, { requestId: 'ngan' }, { refunded: null }, { paymentSeq: 0 }]) check(await ask(bad), 400)
  assert.equal(audit(order), 85000); assert.equal(one(`SELECT COUNT(*) FROM yshop_store_order_refund WHERE order_id=${order.id}`), '0')
  const free = await qr([[30000, 1], [0, 2]]); check(await giveBack(free, [0, 1]), 400)
  const qrPaid = await qr(undefined, { unpaid: true })
  check(await app('POST', '/store/table/orders/vietqr', { body: { orderId: qrPaid.orderId, requestId: qrPaid.requestId } }))
  check(await vietQrWebhook({ orderCode: String(qrPaid.id), linkId: 'SIM-' + qrPaid.id, reference: uid(), receiver: 'SIM-SHOP-' + SHOP, amount: qrPaid.total, currency: 'VND' }))
  assert.equal(one(`SELECT pay_type FROM yshop_store_order WHERE id=${qrPaid.id}`), 'vietqr_simulated')
  assert.equal((await detail(qrPaid)).refundable, false); check(await ask({}, qrPaid), 404)
})

test('Gửi lặp chỉ trả một lần, hai người cùng hoàn thì người sau bị chặn', async () => {
  const order = await qr([[30000, 5]]); const view = await detail(order); const body = request(view, [1])
  const same = await Promise.all(Array.from({ length: 6 }, () => send(order, body))); same.forEach(result => check(result))
  assert.equal(new Set(same.map(result => JSON.stringify(result.data))).size, 1); assert.equal(audit(order), 120000)
  check(await send(order, { ...body, reason: 'Lý do khác' }), 409)
  const rivals = await Promise.all(Array.from({ length: 5 }, () => detail(order).then(now => send(order, request({ ...now, refunded: '30000' }, [1])))))
  assert.equal(rivals.filter(result => result.code === 0).length, 1); assert.ok(rivals.filter(result => result.code).every(result => result.code === 409))
  assert.equal(audit(order), 90000); assert.deepEqual(check(await send(order, body)), same[0].data)
})

test('Hoàn và hủy cùng lúc: tiền trả khách không vượt số đã thu', async () => {
  for (let round = 0; round < 6; round++) {
    const order = await qr(); const body = request(await detail(order), [1])
    const [back, stop] = await Promise.all([send(order, body), cancel(order, 'cash')])
    assert.equal([back, stop].filter(result => result.code === 0).length, 1, `${back.msg} / ${stop.msg}`)
    assert.ok([back, stop].some(result => result.code === 409)); assert.equal(audit(order), back.code === 0 ? 55000 : 0)
  }
})

test('Tồn kho: chưa pha thì trả đúng số ly, hủy sau đó không trả trùng, đã pha thì không trả', async () => {
  const order = await qr([[30000, 3]]); const [item] = order.items; assert.deepEqual(stockOf(item), { product: 47, sku: 47 })
  assert.equal(check(await giveBack(order, [1])).restocked, true); assert.deepEqual(stockOf(item), { product: 48, sku: 48 })
  check(await cancel(order, 'cash', { refunded: '30000' })); assert.deepEqual(stockOf(item), { product: 50, sku: 50 })
  const made = await qr([[30000, 3]]); await prepare(made, 'PREPARING', 'READY', 'COMPLETED')
  assert.equal(check(await giveBack(made, [1])).restocked, false); assert.deepEqual(stockOf(made.items[0]), { product: 47, sku: 47 })
  const gone = await qr([[30000, 2]]); sql(`UPDATE yshop_store_product_attr_value SET sku='L' WHERE product_id=${gone.items[0].id}`)
  assert.equal(check(await giveBack(gone, [1])).restocked, false); assert.equal(stockOf(gone.items[0]).product, 48); assert.equal(audit(gone), 30000)
})

test('Tem: ly hoàn trước khi pha không có tem, hoàn lúc đang pha thì bỏ tem chưa in', async () => {
  const early = await qr([[30000, 2], [25000, 1]]); check(await giveBack(early, [0, 1])); await prepare(early, 'PREPARING')
  assert.deepEqual((await labels(early)).map(job => [job.title, job.cupNumber, job.totalCups, job.labelCount]), [[early.items[0].title, 1, 2, 2], [early.items[0].title, 2, 2, 2]])
  const order = await qr([[30000, 3]], { note: 'Ít đá' }); await prepare(order, 'PREPARING')
  const [first] = await labels(order); const state = (action, attempt) => admin('PUT', base + 'guest-label-state', { token: owner, body: { id: first.id, shopId: SHOP, attempt, action } })
  check(await state('CLAIM', 0)); check(await state('CONFIRM', 1))
  check(await giveBack(order, [1])); const left = await labels(order)
  assert.deepEqual(left.map(job => [job.cupNumber, job.status, job.labelCount]).sort(), [[1, 'PRINTED', 2], [2, 'PENDING', 2]])
  assert.deepEqual(sql(`SELECT status,cup_number FROM yshop_store_guest_label_job WHERE order_id=${order.id} AND status='VOID'`), [['VOID', '3']])
  assert.equal(one(`SELECT COUNT(*) FROM yshop_store_guest_label_event e JOIN yshop_store_guest_label_job j ON j.id=e.job_id WHERE j.order_id=${order.id} AND e.action='VOID'`), '1')
  check(await giveBack(order, [1])); assert.deepEqual((await labels(order)).map(job => job.status), ['PRINTED'])
  const voided = num(`SELECT MIN(id) FROM yshop_store_guest_label_job WHERE order_id=${order.id} AND status='VOID'`)
  check(await admin('PUT', base + 'guest-label-state', { token: owner, body: { id: voided, shopId: SHOP, attempt: 0, action: 'CLAIM' } }), 409)
})

test('Ca: khoản hoàn vào ca đang mở, ca đã đóng không đổi số', async () => {
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${BRANCH},'QA hoàn món',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,1,'' FROM yshop_store_shop WHERE id=${SHOP} ON DUPLICATE KEY UPDATE status=1;
    UPDATE yshop_store_order SET shop_id=1 WHERE shop_id=${BRANCH}; UPDATE yshop_store_guest_cash_ledger SET shop_id=1 WHERE shop_id=${BRANCH}; DELETE FROM yshop_store_cash_shift WHERE shop_id=${BRANCH}`)
  const shift = (path, body) => post('cash-shift/' + path, { shopId: BRANCH, ...body })
  const order = await qr(undefined, { unpaid: true })
  sql(`UPDATE yshop_store_order SET shop_id=${BRANCH} WHERE id=${order.id}; UPDATE yshop_store_product SET shop_id=${BRANCH} WHERE id IN (${order.items.map(item => item.id)}); UPDATE yshop_store_table SET shop_id=${BRANCH} WHERE id=${order.at.id}`)
  order.shopId = BRANCH
  const morning = check(await shift('open', { openingCash: '100000' })); check(await cash(order))
  check(await giveBack(order, [0, 1]))
  const closed = check(await shift('close', { shiftId: morning.id, countedCash: '160000', expectedCash: '160000' }))
  assert.deepEqual([closed.expectedCash, closed.totals.gross, closed.totals.refund, closed.totals.refundCount], ['160000', '85000', '25000', 1])
  const evening = check(await shift('open', { openingCash: '200000' })); check(await giveBack(order, [1]))
  const now = check(await get('cash-shift/current', { shopId: BRANCH })).shift; assert.deepEqual([now.id, now.expectedCash, now.totals.refund], [evening.id, '170000', '30000'])
  const again = check(await get('cash-shift/history', { shopId: BRANCH, pageNo: 1, pageSize: 10 })).list.find(item => item.id === morning.id)
  assert.deepEqual([again.expectedCash, again.countedCash, again.totals.refund], ['160000', '160000', '25000']); assert.equal(audit(order), 30000)
})

test('Hoàn đúng lúc đóng ca: khoản hoàn hoặc nằm trong số chốt, hoặc nằm ngoài ca', async () => {
  const shift = (path, body) => post('cash-shift/' + path, { shopId: BRANCH, ...body })
  for (let round = 0; round < 5; round++) {
    sql(`DELETE FROM yshop_store_cash_shift WHERE shop_id=${BRANCH}`)
    const order = await qr()
    sql(`UPDATE yshop_store_order SET shop_id=${BRANCH} WHERE id=${order.id}; UPDATE yshop_store_guest_cash_ledger SET shop_id=${BRANCH} WHERE order_id=${order.id};
      UPDATE yshop_store_product SET shop_id=${BRANCH} WHERE id IN (${order.items.map(item => item.id)})`); order.shopId = BRANCH
    const open = check(await shift('open', { openingCash: '100000' })); const body = request(await detail(order), [1])
    const [back, close] = await Promise.all([send(order, body), shift('close', { shiftId: open.id, countedCash: '100000', expectedCash: '100000' })])
    check(back); assert.equal(back.data.restocked, true)
    const inside = num(`SELECT COUNT(*) FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id} AND shift_id=${open.id}`)
    if (close.code === 0) assert.deepEqual([inside, close.data.expectedCash], [0, '100000'])
    else { check(close, 409); assert.equal(inside, 1); assert.equal(check(await get('cash-shift/current', { shopId: BRANCH })).shift.expectedCash, '70000') }
    assert.equal(audit(order), 55000)
  }
})

test('Tổng quan và Excel tính theo số ly và số tiền còn lại', async () => {
  const at = (await qr()).at; assert.ok(at)
  sql(`UPDATE yshop_store_order SET shop_id=1 WHERE shop_id=${BRANCH}; UPDATE yshop_store_guest_cash_ledger SET shop_id=1 WHERE shop_id=${BRANCH}`)
  const order = await qr([[30000, 2], [25000, 1]]); check(await giveBack(order, [1, 1]))
  sql(`UPDATE yshop_store_order SET shop_id=${BRANCH} WHERE id=${order.id}; UPDATE yshop_store_guest_cash_ledger SET shop_id=${BRANCH} WHERE order_id=${order.id}`)
  const board = check(await admin('GET', `${base}dashboard?shopId=${BRANCH}`, { token: owner }))
  assert.deepEqual(board.today, { orders: 1, cups: 1, averageValue: '30000' }); assert.equal(board.revenue.at(-1).net, '30000')
  assert.deepEqual(board.topToday.map(item => item.cups), [1])
  const file = await fetch(`${BASE}/admin-api${base}desk-history/export-excel?shopId=${BRANCH}`, { headers: { Authorization: 'Bearer ' + owner } })
  const [line] = xlsxRows(Buffer.from(await file.arrayBuffer())).filter(item => item['Mã đơn'] === order.orderId)
  assert.deepEqual([line['Đã thu (₫)'], line['Đã hoàn (₫)'], line['Phương thức hoàn'], line['Còn phải thu (₫)']], [85000, 55000, 'Tiền mặt', 0])
  assert.match(Object.values(line).join('\n'), /Đã hoàn 1 ly/)
})

test('Hoàn đơn hôm trước không chiếm lại bàn, tệp Excel đơn QR có số đã hoàn', async () => {
  const order = await qr(); await prepare(order, 'PREPARING', 'READY', 'COMPLETED')
  const state = async () => check(await get('desk-tables/detail', { shopId: SHOP, tableId: order.at.id })).table.state
  assert.equal(await state(), 'AWAITING_CLEAR')
  sql(`UPDATE yshop_store_order SET create_time=NOW()-INTERVAL 30 HOUR, update_time=NOW()-INTERVAL 30 HOUR WHERE id=${order.id}`); assert.equal(await state(), 'EMPTY')
  check(await giveBack(order, [1])); assert.equal(await state(), 'EMPTY')
  const file = await fetch(`${BASE}/admin-api${base}guest-history/export-excel?shopId=${SHOP}&tableId=${order.at.id}`, { headers: { Authorization: 'Bearer ' + owner } })
  const [line] = xlsxRows(Buffer.from(await file.arrayBuffer()))
  assert.deepEqual([line['Trạng thái thanh toán'], line['Số tiền phải trả (₫)'], line['Đã hoàn (₫)']], ['Đã hoàn một phần', 85000, 30000])
})

test('Quyền: cần quyền hủy và hoàn tiền, đúng chi nhánh', async () => {
  const order = await qr(); const body = request(await detail(order), [1])
  check(await send(order, body, barista), 403); check(await get('partial-refund', { id: order.id, shopId: SHOP }, barista), 403)
  check(await post('partial-refund', { id: order.id, shopId: order.shopId, ...body }, 'sai-token'), 401)
  check(await send(order, body, manager({ roleId: 91001, shop: 2 })), 403)
  assert.equal(check(await send(order, body, cashier)).refunded, '30000')
})
