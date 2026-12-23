import test from 'node:test'
import assert from 'node:assert/strict'
import { admin, app, staff, product, table, tableOrder, sql, num, uid, SHOP, stockOf } from './lib.mjs'

function check(r, code = 0) {
  assert.equal(r.code, code, `HTTP ${r.http}: ${r.msg} (${r.code}, cần ${code})`)
  return r.data
}
const post = (path, body) => app('POST', '/store/table/' + path, { body })
const line = ({ id: productId, sku }, quantity = 1) => ({ productId, sku, quantity })
const stock = (item, n) => assert.deepEqual(stockOf(item), { product: n, sku: n })
const count = at => num(`SELECT COUNT(*) FROM yshop_store_order WHERE guest_table_id=${at.id}`)

test('QR bàn sai, bị khóa và đổi mã', async () => {
  const at = table()
  const resolve = token => app('GET', '/store/table/resolve?token=' + token)
  const expected = { tableId: at.id, shopId: SHOP, label: at.label }
  assert.deepEqual(check(await resolve(at.token)), expected)
  check(await resolve('bad'), 404)
  sql(`UPDATE yshop_store_table SET enabled=0 WHERE id=${at.id}`)
  check(await resolve(at.token), 404)
  const fresh = uid() + uid().slice(0, 11)
  sql(`UPDATE yshop_store_table SET enabled=1,token='${fresh}' WHERE id=${at.id}`)
  check(await resolve(at.token), 404)
  assert.deepEqual(check(await resolve(fresh)), expected)
})

// Mã riêng để trang của khách mở lại giỏ hàng và nêu đúng món cần sửa.
const UNAVAILABLE = 1009000102, VOUCHER = 1009000103
for (const [name, fields, options = {}, size = 1, code = 400] of [
  ...[0, -1, 1000].map(quantity => [`số lượng ${JSON.stringify(quantity)}`, { quantity }]),
  ['51 dòng', {}, {}, 51], ['trùng SKU', {}, {}, 2],
  ['món ẩn', {}, { show: 0 }, 1, UNAVAILABLE], ['món khác chi nhánh', {}, { shop: SHOP + 1 }, 1, UNAVAILABLE],
  ['SKU trống', { sku: '' }, {}, 1, UNAVAILABLE], ['không đủ tồn kho', {}, { stock: 0 }, 1, UNAVAILABLE], ['ghi chú 121 ký tự', { note: 'á'.repeat(121) }],
  ['ghi chú xuống dòng', { note: 'ít\nđá' }],
  ['ghi chú 120 ký tự', { note: 'á'.repeat(120) }, {}, 1, 0],
  ['ghi chú tiếng Việt và emoji', { note: 'Ít đường, thêm đá 🧋' }, {}, 1, 0],
]) test('Báo giá: ' + name, async () => {
  const { token } = table()
  const skus = size === 51 ? Array.from({ length: size }, (_, i) =>
    ({ sku: 'M' + i, price: 30000, stock: 10 })) : undefined
  const item = product({ stock: 1200, skus, ...options })
  const items = Array.from({ length: size }, (_, i) => ({
    ...line(item), sku: skus?.[i].sku ?? item.sku, ...fields
  }))
  const q = check(await post('quote', { token, items }), code)
  if (!code) {
    assert.equal(q.items[0].note, fields.note)
    assert.equal(q.total, '30000')
  }
})

for (const [name, prices, quantity, code] of [
  ['đúng trần', [999999999], 1, 0], ['vượt trần dòng', [500000000], 2, 400],
  ['vượt trần đơn', [600000000, 400000000], 1, 400],
]) test('Tiền VND ' + name, async () => {
  const at = table(), items = prices.map(price => ({ item: product({ price }), quantity }))
  const q = check(await post('quote', { token: at.token, items: items.map(x => line(x.item, quantity)) }), code)
  const order = check(await tableOrder({ at, items }), code)
  if (!code) for (const data of [q, order]) {
    assert.equal(data.currency, 'VND')
    assert.equal(data.total, '999999999')
  }
  assert.equal(count(at), code ? 0 : 1)
  for (const { item } of items) stock(item, code ? 50 : 49)
})

test('Hết hàng giữa lúc báo giá và gửi đơn: nêu tên món, gửi lại được sau khi có hàng', async () => {
  const item = product({ stock: 1, name: 'Trà đào thử' }), at = table(), requestId = uid()
  check(await post('quote', { token: at.token, items: [line(item)] }))
  sql(`UPDATE yshop_store_product_attr_value SET stock=0 WHERE product_id=${item.id}`)
  const rejected = await tableOrder({ items: [{ item }], at, requestId })
  check(rejected, UNAVAILABLE)
  assert.match(rejected.msg, /Trà đào thử/)
  sql(`UPDATE yshop_store_product_attr_value SET stock=1 WHERE product_id=${item.id}`)
  check(await tableOrder({ items: [{ item }], at, requestId }))
  assert.equal(count(at), 1)
})

test('Voucher sai dùng mã lỗi riêng, món hết hàng không bị báo thành lỗi voucher', async () => {
  const { token } = table()
  check(await post('quote', { token, items: [line(product())], voucherCode: 'KHONG-CO' }), VOUCHER)
  check(await post('quote', { token, items: [line(product({ stock: 0 }))], voucherCode: 'KHONG-CO' }), UNAVAILABLE)
})

test('Biên nhận trả lại đủ món, tùy chọn và ghi chú, giữ giá lúc đặt', async () => {
  const item = product({ price: 32000, skus: [{ sku: 'M,Ít đá', price: 32000, stock: 5 }], name: 'Cà phê sữa' })
  const o = await tableOrder({ items: [{ item, quantity: 2, note: 'Ít ngọt' }] })
  sql(`UPDATE yshop_store_product SET store_name='Tên mới',price=99000 WHERE id=${item.id};
    UPDATE yshop_store_product_attr_value SET price=99000 WHERE product_id=${item.id}`)
  const saved = check(await post('orders/receipt', { orderId: o.orderId, requestId: o.requestId }))
  assert.deepEqual(saved.items, [{ name: 'Cà phê sữa', quantity: 2, options: ['M', 'Ít đá'], note: 'Ít ngọt', unitPrice: '32000', lineTotal: '64000' }])
})

test('Sai tổng tiền không tạo đơn hoặc trừ kho', async () => {
  const item = product(), at = table()
  check(await tableOrder({ items: [{ item }], at, total: 29999 }), 1009000101)
  assert.equal(count(at), 0)
  stock(item, 50)
})

async function order(quantity = 1) {
  const item = product()
  const o = await tableOrder({ items: [{ item, quantity }] })
  check(o)
  return { ...o, item, shopId: SHOP }
}

test('Gửi lại cùng mã trả đơn cũ, đổi nội dung bị từ chối', async () => {
  const o = await order()
  assert.deepEqual(check(await post('orders', o.body)), o.data)
  check(await post('orders', { ...o.body, items: [{ ...line(o.item), note: 'Ít đá' }] }), 409)
  assert.equal(count(o.at), 1)
  stock(o.item, 49)
})

test('Biên nhận yêu cầu đúng mã đặt hàng', async () => {
  const { orderId, requestId } = await order()
  check(await post('orders/receipt', { orderId, requestId: uid() }), 404)
  assert.equal(check(await post('orders/receipt', { orderId, requestId })).orderId, orderId)
})

for (const same of [true, false]) test(same ? 'Mười lần gửi đồng thời chỉ tạo một đơn' :
  'Tám bàn tranh ly cuối chỉ một bàn đặt được', async () => {
  const item = product({ stock: same ? 50 : 1 }), at = table(), requestId = uid()
  const tables = same ? Array(10).fill(at) : [at, ...Array.from({ length: 7 }, () => table())]
  const results = await Promise.all(tables.map(({ token }) => post('orders', {
    token, requestId: same ? requestId : uid(), expectedTotal: '30000', items: [line(item)]
  })))
  const ok = results.filter(r => r.code === 0)
  assert.equal(ok.length, same ? 10 : 1, JSON.stringify(results.map(r => r.code)))
  assert.equal(new Set(ok.map(r => r.data.orderId)).size, 1)
  for (const r of results) assert.ok([0, UNAVAILABLE].includes(r.code), r.text)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_order WHERE guest_table_id IN (${tables.map(t => t.id)})`), 1)
  stock(item, same ? 49 : 0)
})

const base = '/order/store-order/'
const put = async ({ id, shopId }, action, role, fields) =>
  admin('PUT', base + 'guest-' + action, { token: await staff(role), body: { id, shopId, ...fields } })
const cash = (o, role = 'vncashier', amount = o.total) => put(o, 'cash', role, { amount })
const prep = (o, preparationStatus = 'PREPARING', role = 'vnbarista') =>
  put(o, 'prepare', role, { preparationStatus })
const cancel = (o, expectedPaymentStatus = 'UNPAID', expectedPreparationStatus = 'PENDING',
  reason = 'Khách đổi ý') => put(o, 'cancel', 'admin', { reason, expectedPaymentStatus, expectedPreparationStatus })
const ledger = o => sql(`SELECT event_type,CAST(amount AS UNSIGNED) FROM yshop_store_guest_cash_ledger
  WHERE order_id=${o.id} ORDER BY event_type`)

test('Pha chế không nhảy bước, lùi bước hoặc ghi lặp', async () => {
  const o = await order()
  for (const [state, code] of [['READY',409], ['PREPARING',0], ['PREPARING',0],
    ['PENDING',409], ['READY',0], ['PREPARING',409], ['COMPLETED',0]]) {
    const data = check(await prep(o, state), code)
    if (!code) assert.equal(data.preparationStatus, state)
  }
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_guest_prep_log WHERE order_id=${o.id}`), 3)
})

for (const [name, run, code] of [
  ['Pha chế không được thu tiền', o => cash(o, 'vnbarista'), 403],
  ['Thu ngân không được pha chế', o => prep(o, 'PREPARING', 'vncashier'), 403],
  ['Thu ngân sai chi nhánh', o => cash({ ...o, shopId: SHOP + 1 }), 403],
  ['Pha chế sai chi nhánh', o => prep({ ...o, shopId: SHOP + 1 }), 403],
  ['Thu sai số tiền', o => cash(o, 'vncashier', '30001'), 409],
]) test(name, async () => {
  const o = await order()
  check(await run(o), code)
  assert.deepEqual(ledger(o), [])
  assert.equal(num(`SELECT status FROM yshop_store_order WHERE id=${o.id}`), 0)
})

test('Hai lần thu đồng thời chỉ ghi sổ một lần', async () => {
  const o = await order()
  await staff('vncashier')
  for (const r of await Promise.all([cash(o), cash(o)])) assert.equal(check(r).paymentStatus, 'PAID')
  assert.deepEqual(ledger(o), [['CAPTURE', '30000']])
})

for (const [name, paid, started] of [
  ['chờ chưa thu trả kho', false, false], ['đã thu hoàn đủ tiền', true, false],
  ['đang pha không trả kho', false, true],
]) test('Hủy đơn ' + name, async () => {
  const o = await order(2)
  if (paid) check(await cash(o))
  if (started) check(await prep(o))
  const repeat = reason => cancel(o, paid ? 'PAID' : 'UNPAID', started ? 'PREPARING' : 'PENDING', reason)
  const data = check(await repeat())
  assert.equal(data.preparationStatus, 'CANCELED')
  assert.equal(data.paymentStatus, paid ? 'REFUNDED' : 'UNPAID')
  assert.equal(data.refundedAmount, paid ? '60000' : '0')
  assert.deepEqual(check(await repeat()), data)
  check(await repeat('Sai món'), 409)
  stock(o.item, started || paid ? 48 : 50)
  assert.deepEqual(ledger(o), paid ? [['CAPTURE','60000'], ['REFUND','60000']] : [])
})

for (const [name, first, next] of [
  ['Hủy với trạng thái pha chế cũ', prep, cancel], ['Hủy với trạng thái thu tiền cũ', cash, cancel],
  ['Không thu đơn đã hủy', cancel, cash], ['Không pha đơn đã hủy', cancel, prep],
]) test(name, async () => {
  const o = await order()
  check(await first(o))
  check(await next(o), 409)
})

async function isolated() {
  // Chỉ chi nhánh cấu hình VND mới báo giá được. Tách dữ liệu trước khi thu tiền.
  const o = await order(3)
  const shopId = o.item.id
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${shopId},'QA ${shopId}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,''
    FROM yshop_store_shop WHERE id=${SHOP};
    UPDATE yshop_store_table SET shop_id=${shopId} WHERE id=${o.at.id};
    UPDATE yshop_store_product SET shop_id=${shopId} WHERE id=${o.item.id};
    UPDATE yshop_store_order SET shop_id=${shopId} WHERE id=${o.id}`)
  return { ...o, shopId }
}
const get = async path => admin('GET', base + path, { token: await staff('admin') })
const shift = (id, from, to) => get(`guest-cash-shift?shopId=${id}&from=${from}&to=${to}`)

test('Ca không chấp nhận khoảng rỗng hoặc quá 24 giờ', async () => {
  const { shopId } = await isolated()
  for (const to of ['2026-01-01T00:00:00', '2026-01-02T00:00:01'])
    check(await shift(shopId, '2026-01-01T00:00:00', to), 400)
})

test('Đối soát ca tính thu và hoàn đúng một lần, lấy đầu bỏ cuối', async () => {
  const o = await isolated()
  check(await cash(o, 'admin'))
  check(await cancel(o, 'PAID'))
  sql(`UPDATE yshop_store_guest_cash_ledger SET occurred_at=IF(event_type='CAPTURE',
    '2026-01-01 08:00:00','2026-01-01 09:00:00') WHERE order_id=${o.id}`)
  for (const [from, to, c, r] of [['08','09',1,0], ['09','10',0,1], ['08','10',1,1]]) {
    const time = h => '2026-01-01T' + h + ':00:00'
    const s = check(await shift(o.shopId, time(from), time(to)))
    assert.deepEqual([s.currency,s.captureCount,s.refundCount,s.gross,s.refund,s.net],
      ['VND',c,r,String(c*90000),String(r*90000),String((c-r)*90000)])
  }
})

test('Tổng quan chi nhánh tăng đúng một đơn, ba ly và 90.000 đồng', async () => {
  const o = await isolated()
  const dashboard = async () => check(await get('dashboard?shopId=' + o.shopId))
  const before = await dashboard()
  check(await cash(o, 'admin'))
  const after = await dashboard()
  assert.equal(after.today.orders - before.today.orders, 1)
  assert.equal(after.today.cups - before.today.cups, 3)
  assert.equal(after.today.averageValue, '90000')
  assert.equal(Number(after.revenue.at(-1).net) - Number(before.revenue.at(-1).net), 90000)
  assert.equal(after.topToday[0].cups, 3)
})
