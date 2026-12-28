import test from 'node:test'
import assert from 'node:assert/strict'
import { createHmac } from 'node:crypto'
import { admin, app, staff, product, tableOrder, uid, sql, num, SHOP, vietQrWebhook } from './lib.mjs'

const cashier = await staff('vncashier'), barista = await staff('vnbarista')
const post = (path, body) => app('POST', '/store/' + path, { body })
const desk = (path, body, token = cashier) => admin(body ? 'PUT' : 'GET',
  '/order/store-order/guest-' + path, { token, body: body && { shopId: SHOP, ...body } })
async function check(response, code = 0) {
  const r = await response
  assert.equal(r.code, code, r.msg)
  return r.data
}
function fields(row, expected) {
  for (const [key, value] of Object.entries(expected)) assert.deepEqual(row[key], value, key)
}
async function order(quantity = 1, sku = 'M') {
  const item = product({ skus: [{ sku, price: 30000, stock: 50 }] })
  const o = await tableOrder({ items: [{ item, quantity }] })
  await check(o)
  return { ...o, item, kind: 'table' }
}
const lookup = (o, action, requestId = o.requestId) =>
  post(o.kind + '/orders/' + action, { orderId: o.orderId, requestId })
const receipt = o => check(lookup(o, 'receipt'))
const change = (o, action, body, token) =>
  desk((o.kind === 'delivery' ? 'delivery-' : '') + action, { id: o.id, ...body }, token)
const cash = o => check(change(o, 'cash', { amount: o.total }))
const transfer = o => check(change(o, 'transfer', { amount: o.total }))
const prepare = (o, preparationStatus) => check(change(o, 'prepare', { preparationStatus }, barista))
const cancel = (o, expectedPaymentStatus, expectedPreparationStatus = 'PENDING') =>
  check(change(o, 'cancel', { expectedPaymentStatus, expectedPreparationStatus, reason: 'Khách đổi ý',
    refundMethod: sql(`SELECT method FROM yshop_store_guest_cash_ledger WHERE order_id=${o.id} AND event_key='capture'`)[0]?.[0] }))
async function intent(o) {
  const qr = await check(lookup(o, 'vietqr'))
  fields(qr, { orderCode: String(o.id), amount: o.total, currency: 'VND', simulated: true, status: 'PENDING' })
  return { orderCode: String(o.id), linkId: 'SIM-' + o.id, reference: uid(),
    receiver: 'SIM-SHOP-' + SHOP, amount: o.total, currency: 'VND' }
}
const settled = { outcome: 'SETTLED', reason: 'MATCHED' }
const events = o => num(`SELECT COUNT(*) FROM yshop_store_guest_vietqr_event WHERE order_id=${o.id}`)

test('VietQR tạo lại cùng yêu cầu, từ chối mã sai và đơn đã trả', async () => {
  const o = await order()
  await check(lookup(o, 'vietqr', uid()), 404)
  const first = await check(lookup(o, 'vietqr'))
  assert.deepEqual(await check(lookup(o, 'vietqr')), first)
  const e = await intent(o)
  for (let i = 0; i < 2; i++) assert.deepEqual(await check(vietQrWebhook(e)), settled)
  await check(vietQrWebhook({ ...e, amount: '30001' }), 409)
  assert.equal(events(o), 1)
  fields(await receipt(o), { paymentStatus: 'PAID' })
  await check(lookup(o, 'vietqr'), 409)
})

test('VietQR từ chối chữ ký sai và nội dung bị sửa', async () => {
  const o = await order(), e = await intent(o)
  const signature = createHmac('sha256', process.env.YSHOP_TEST_VIETQR_KEY).update(JSON.stringify(e)).digest('hex')
  await check(vietQrWebhook(e, { signature: '0'.repeat(64) }), 401)
  await check(vietQrWebhook({ ...e, amount: '30001' }, { signature }), 401)
  assert.equal(events(o), 0)
  fields(await receipt(o), { paymentStatus: 'UNPAID' })
})

for (const [name, patch, reason, pay = cash] of [
  ['thiếu tiền', { amount: '29999' }, 'AMOUNT_MISMATCH'],
  ['thừa tiền', { amount: '30001' }, 'AMOUNT_MISMATCH'],
  ['sai người nhận', { receiver: 'SIM-SHOP-2' }, 'RECEIVER_MISMATCH'],
  ['sai tiền tệ', { currency: 'USD' }, 'CURRENCY_MISMATCH'],
  ['sai liên kết', { linkId: uid() }, 'LINK_MISMATCH'],
  ['không có đơn', { orderCode: '9007199254740991' }, 'ORDER_NOT_FOUND'],
  ['quá 15 phút', {}, 'EXPIRED'],
  ['đã thu tiền mặt', {}, 'ALREADY_PAID'],
  ['đã nhận chuyển khoản', {}, 'ALREADY_PAID', transfer],
  ['đơn đã hủy', {}, 'ORDER_CLOSED'],
]) test('VietQR chuyển rà soát khi ' + name, async () => {
  const o = await order(), e = await intent(o)
  if (reason === 'EXPIRED') sql(`UPDATE yshop_store_guest_vietqr_intent SET created_at=created_at-INTERVAL 16 MINUTE WHERE order_id=${o.id}`)
  if (reason === 'ALREADY_PAID') await pay(o)
  if (reason === 'ORDER_CLOSED') {
    await cancel(o, 'UNPAID')
    await check(lookup(o, 'vietqr'), 409)
  }
  const snapshot = () => sql(`SELECT * FROM yshop_store_order WHERE id=${o.id}`)
  const before = snapshot()
  assert.deepEqual(await check(vietQrWebhook({ ...e, ...patch })), { outcome: 'REVIEW', reason })
  assert.deepEqual(snapshot(), before)
})

test('Sáu giao dịch VietQR đồng thời chỉ thu một lần', async () => {
  const o = await order(), e = await intent(o)
  const results = await Promise.all(Array.from({ length: 6 }, () => check(vietQrWebhook({ ...e, reference: uid() }))))
  assert.deepEqual(results.filter(r => r.outcome === 'SETTLED'), [settled])
  assert.deepEqual(results.filter(r => r.outcome === 'REVIEW'), Array(5).fill({ outcome: 'REVIEW', reason: 'ALREADY_PAID' }))
  assert.equal(events(o), 6)
  fields(await receipt(o), { paymentStatus: 'PAID' })
})

const page = (path, n = 1, size = 100, token) =>
  desk(`${path}${path.includes('?') ? '&' : '?'}shopId=${SHOP}&pageNo=${n}&pageSize=${size}`, null, token)
for (const view of ['Biên nhận', 'Lịch sử quầy']) test(view + ' chờ đối soát hoàn tiền khi hủy đơn bàn VietQR', async () => {
  const o = await order()
  assert.deepEqual(await check(vietQrWebhook(await intent(o))), settled)
  fields(await cancel(o, 'PAID'), { paymentStatus: 'REFUND_REVIEW' })
  const row = view === 'Biên nhận' ? await receipt(o) :
    (await check(page('history?tableId=' + o.at.id))).list.find(r => r.id === o.id)
  fields(row, { preparationStatus: 'CANCELED', paymentStatus: 'REFUND_REVIEW' })
})

test('Rà soát VietQR lọc theo trạng thái, giới hạn ghi chú và quyền', async () => {
  const e = await intent(await order())
  await check(vietQrWebhook({ ...e, amount: '1' }))
  const path = 'vietqr-review'
  const find = async flag => (await check(page(path + '?reviewed=' + flag))).list.find(r => r.reference === e.reference)
  const { id } = await find(false)
  const note = (reason, token) => desk(path, { id, reason }, token)
  await check(page(path, 1, 10, barista), 403)
  await check(note('Sai tiền', barista), 403)
  const reason = 'đ'.repeat(200)
  for (const bad of [undefined, ' ', reason + 'đ']) await check(note(bad), 400)
  fields(await check(note(reason)), { reviewed: true, reviewReason: reason })
  await check(note('Khác'), 409)
  assert.equal(await find(false), undefined)
  fields(await find(true), { reviewed: true, reviewReason: reason })
})

const destinationId = 'vn-pilot-boundary'
for (const [suffix, name, distanceMeters, code] of [
  ['in-range', 'trong vùng', 1500, 0], ['boundary', 'đúng ranh giới', 3000, 0],
  ['outside', 'ngoài vùng', null, 409], ['unavailable', 'không có tuyến', null, 503],
]) test('Báo phí giao hàng ' + name, async () => {
  const destinationId = 'vn-pilot-' + suffix
  const quote = await check(post('delivery/quote', { shopId: SHOP, destinationId }), code)
  if (!code) fields(quote, { destinationId, distanceMeters, maxDistanceMeters: 3000,
    deliveryFee: '15000', minimumOrderAmount: '35000', currency: 'VND', simulated: true })
})

function cart(price = 35000) {
  const item = product({ price })
  return { shopId: SHOP, destinationId, requestId: uid(), expectedTotal: String(price + 15000),
    items: [{ productId: item.id, sku: item.sku, quantity: 1 }] }
}
const create = body => post('delivery/orders', body)
async function delivery() {
  const body = cart(), data = await check(create(body))
  fields(data, { total: '50000', currency: 'VND' })
  const id = num(`SELECT id FROM yshop_store_order WHERE order_id='${data.orderId}'`)
  return { ...data, id, kind: 'delivery', requestId: body.requestId, body, data }
}

test('Báo giá giao hàng dùng giá mới nhất của quán và đặt được với tổng đó', async () => {
  const body = cart(35000), { items } = body
  const quote = () => check(post('delivery/orders/quote', { shopId: SHOP, destinationId, items }))
  fields(await quote(), { subtotal: '35000', deliveryFee: '15000', total: '50000', minimumOrderAmount: '35000' })
  sql(`UPDATE yshop_store_product_attr_value SET price=40000 WHERE product_id=${items[0].productId}`)
  await check(create(body), 1009000101)
  const { total } = await quote()
  assert.equal(total, '55000')
  await check(create({ ...body, requestId: uid(), expectedTotal: total }))
  await check(post('delivery/orders/quote', { shopId: SHOP, destinationId, items: [{ ...items[0], quantity: 51 }] }), 1009000102)
})

test('Giao hàng tính ngưỡng trước phí và từ chối tổng sai', async () => {
  await check(create(cart(34999)), 400)
  await check(create({ ...cart(), expectedTotal: '35000' }), 1009000101)
})

test('Giao hàng đặt lại không trùng, thu đủ phí và hoàn tất pha chế', async () => {
  const o = await delivery()
  assert.deepEqual(await check(create(o.body)), o.data)
  const amounts = { subtotal: '35000', deliveryFee: '15000', total: '50000', destinationId, distanceMeters: 3000 }
  fields(await receipt(o), { ...amounts, paymentStatus: 'UNPAID', preparationStatus: 'PENDING' })
  await check(change(o, 'cash', { amount: '35000' }), 409)
  fields(await cash(o), { amount: '50000', paymentStatus: 'PAID' })
  for (const preparationStatus of ['PREPARING', 'READY', 'COMPLETED']) {
    fields(await prepare(o, preparationStatus), { preparationStatus })
    fields(await receipt(o), { ...amounts, preparationStatus, paymentStatus: 'PAID' })
  }
})

test('Giao hàng nhận chuyển khoản đủ cả phí, bấm lại không ghi trùng, không lẫn với đơn tại bàn', async () => {
  const o = await delivery(), atTable = await order()
  await check(change(o, 'transfer', { amount: '35000' }), 409)
  await check(change(o, 'transfer', { amount: '50000' }, barista), 403)
  await check(change({ ...o, kind: 'table' }, 'transfer', { amount: '50000' }), 404)
  await check(change({ ...atTable, kind: 'delivery' }, 'transfer', { amount: atTable.total }), 404)
  const first = await transfer(o)
  fields(first, { amount: '50000', paymentStatus: 'PAID', paymentMethod: 'bank_transfer' })
  assert.deepEqual(await transfer(o), first)
  await check(change(o, 'cash', { amount: '50000' }), 409)
  fields(await receipt(o), { paymentStatus: 'PAID', paymentMethod: 'bank_transfer', total: '50000' })
  fields((await check(page('delivery-history'))).list.find(r => r.id === o.id),
    { paymentStatus: 'PAID', paymentMethod: 'bank_transfer' })
  assert.deepEqual(books(o), [['CAPTURE', 'bank_transfer', '50000']])
})

const books = o => sql(`SELECT event_type,method,CAST(amount AS UNSIGNED) FROM yshop_store_guest_cash_ledger
  WHERE order_id=${o.id} ORDER BY event_type`)
for (const [method, paymentStatus, refundedAmount, ledgerMethod] of [
  ['chuyển khoản', 'REFUNDED', '50000', 'bank_transfer'], ['tiền mặt', 'REFUNDED', '50000', 'cash'], ['VietQR', 'REFUND_REVIEW', '0'],
]) test('Hủy đơn giao hàng đã trả bằng ' + method, async () => {
  const o = await delivery()
  if (method === 'VietQR') assert.deepEqual(await check(vietQrWebhook(await intent(o))), settled)
  else await (method === 'chuyển khoản' ? transfer : cash)(o)
  fields(await receipt(o), { paymentStatus: 'PAID' })
  fields(await cancel(o, 'PAID'), { paymentStatus, refundedAmount })
  fields(await receipt(o), { paymentStatus, preparationStatus: 'CANCELED' })
  assert.deepEqual(books(o), ledgerMethod ? ['CAPTURE', 'REFUND'].map(event => [event, ledgerMethod, '50000']) : [])
})

const labels = (n, size = 100) => check(page('label-queue', n, size, barista))
async function jobs(o) {
  const rows = []
  for (let n = 1; ; n++) {
    const { list, total } = await labels(n)
    rows.push(...list.filter(r => r.orderId === o.id))
    if (n * 100 >= total) return rows
  }
}
const act = (id, action, attempt, reason, token = barista) =>
  desk('label-state', { id, action, attempt, reason }, token)

test('Phần trăm đường ghi rõ tên trên hàng chờ, tem và biên nhận, giữ nguyên sau khi sửa món', async () => {
  const item = product({ skus: [{ sku: '50%,Ít đá,M,Trân châu', price: 40000, stock: 5 }] })
  sql(`INSERT INTO yshop_store_product_attr (product_id,attr_name,attr_values) VALUES
    (${item.id},'Size','M,L'),(${item.id},'Đường','100%,50%,0%'),(${item.id},'Đá','Ít đá,Không đá'),(${item.id},'Topping','Trân châu')`)
  const options = ['50% đường', 'Ít đá', 'M', 'Trân châu']
  const o = { ...await tableOrder({ items: [{ item }] }), item, kind: 'table' }
  await check(o)
  sql(`UPDATE yshop_store_product_attr SET attr_name='Độ ngọt' WHERE product_id=${item.id} AND attr_name='Đường'`)
  assert.deepEqual((await receipt(o)).items[0].options, options)
  const queued = await check(admin('GET', `/order/store-order/guest-queue?shopId=${SHOP}&tableId=${num(
    `SELECT guest_table_id FROM yshop_store_order WHERE id=${o.id}`)}&pageNo=1&pageSize=10`, { token: barista }))
  fields(queued.list[0].items[0], { sku: item.sku, options })
  await prepare(o, 'PREPARING')
  assert.deepEqual((await jobs(o))[0].options, options)
})

test('Mỗi ly có tem đánh số, tùy chọn và phân trang, hủy đơn thì ẩn tem', async () => {
  const o = await order(3, 'M,Trân châu')
  assert.deepEqual(await jobs(o), [])
  await prepare(o, 'PREPARING')
  const rows = await jobs(o)
  assert.equal(rows.length, 3)
  rows.forEach((row, i) => fields(row, { cupNumber: i + 1, totalCups: 3, title: o.item.title,
    tableLabel: o.at.label, options: ['M', 'Trân châu'], status: 'PENDING', attempt: 0 }))
  const first = await labels(1, 2), second = await labels(2, 1)
  assert.equal(first.list.length, 2)
  assert.deepEqual(second.list, [first.list[1]])
  await cancel(o, 'UNPAID', 'PREPARING')
  assert.deepEqual(await jobs(o), [])
})

test('Tem chỉ cho pha chế nhận, báo lỗi, in lại một lần đồng thời và xác nhận đúng lượt', async () => {
  const o = await order()
  await prepare(o, 'PREPARING')
  const [{ id }] = await jobs(o)
  await check(page('label-queue'), 403)
  await check(act(id, 'CLAIM', 0, undefined, cashier), 403)
  await check(act(id, 'CONFIRM', 0), 409)
  fields(await check(act(id, 'CLAIM', 0)), { status: 'UNKNOWN', attempt: 1 })
  await check(act(id, 'FAIL', 1), 400)
  fields(await check(act(id, 'FAIL', 1, 'Hết giấy')), { status: 'FAILED', attempt: 1 })
  await check(act(id, 'RETRY', 1), 400)
  const retries = await Promise.all([1, 2].map(() => act(id, 'RETRY', 1, 'Đã nạp giấy')))
  assert.deepEqual(retries.map(r => r.code).sort(), [0, 409])
  fields(retries.find(r => !r.code).data, { status: 'UNKNOWN', attempt: 2 })
  await check(act(id, 'CONFIRM', 1), 409)
  fields(await check(act(id, 'CONFIRM', 2)), { status: 'PRINTED', attempt: 2 })
  await check(act(id, 'RETRY', 2, 'In lại'), 409)
  fields((await jobs(o))[0], { status: 'PRINTED', attempt: 2 })
})
