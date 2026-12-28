// Thu, hủy và hoàn tiền cho đơn quầy (POS-08): tiền khách đưa, hoàn sau, ngày hoàn, đối chiếu theo nguồn đơn.
import test from 'node:test'
import assert from 'node:assert/strict'
import { BASE, SHOP, admin, app, staff, manager, product, table, tableOrder, sql, one, num, uid, stockOf, vietQrWebhook, xlsxRows } from './lib.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const base = '/order/store-order/'
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const act = (order, action, body, token = owner) => admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: order.shopId, ...body } })
const cash = (order, tendered, token) => act(order, 'cash', { amount: order.total, tendered }, token)
const transfer = (order, token) => act(order, 'transfer', { amount: order.total }, token)
const prepare = (order, preparationStatus) => act(order, 'prepare', { preparationStatus })
const cancel = (order, expectedPaymentStatus, refundMethod, expectedPreparationStatus = 'PENDING', token) =>
  act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus, expectedPreparationStatus, refundMethod }, token)
const refund = (order, refundMethod, token) => act(order, 'refund', { amount: order.total, refundMethod }, token)
const ledger = order => sql(`SELECT event_type,method,CAST(amount AS UNSIGNED),IFNULL(CAST(tendered AS UNSIGNED),'-') FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id} ORDER BY id`)
const get = async (path, query) => check(await admin('GET', `${base}${path}?${new URLSearchParams(query)}`, { token: owner }))
const history = async (shopId, query = {}) => (await get('guest-history', { shopId, pageNo: 1, pageSize: 50, ...query })).list
const vietnamDay = (offset = 0) => new Date(Date.now() + offset * 86_400_000).toLocaleDateString('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' })
const shift = (shopId, day) => get('guest-cash-shift', { shopId, from: day + 'T00:00:00', to: day + 'T23:59:59' })
const stock = (item, n) => assert.deepEqual(stockOf(item), { product: n, sku: n })

async function counter({ price = 44000, quantity = 1, mode = 'PICKUP', note, stock } = {}) {
  const item = product({ price, ...(stock ? { stock } : {}) }); const total = String(price * quantity)
  const at = mode === 'DINE_IN' ? table() : undefined
  const order = check(await admin('POST', base + 'counter-create', { token: cashier, body: { shopId: SHOP, serviceMode: mode, tableId: at?.id,
    items: [{ productId: item.id, sku: item.sku, quantity, ...(note ? { note } : {}) }], requestId: uid(), expectedTotal: total } }))
  return { ...order, item, at }
}
async function qr({ price = 32000, quantity = 2 } = {}) {
  const item = product({ price }); const order = await tableOrder({ items: [{ item, quantity }] }); check(order)
  return { ...order, item, shopId: SHOP }
}
/** Chỉ chi nhánh mẫu nhận đơn, nên đặt ở đó rồi chuyển sang chi nhánh riêng của test trước khi thu tiền. */
function branch() {
  const id = product().id
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${id},'QA ${id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,'' FROM yshop_store_shop WHERE id=${SHOP}`)
  return id
}
function move(order, shopId) {
  sql(`UPDATE yshop_store_order SET shop_id=${shopId} WHERE id=${order.id}; UPDATE yshop_store_product SET shop_id=${shopId} WHERE id=${order.item.id};
    UPDATE yshop_store_table SET shop_id=${shopId} WHERE id=${order.at?.id ?? 0}`)
  return { ...order, shopId }
}

test('Tiền khách đưa và tiền thối tách khỏi doanh thu, bấm lại trả đúng lần thu đầu', async () => {
  const order = await counter()
  const first = check(await cash(order, '100000', cashier))
  assert.deepEqual([first.amount, first.tendered, first.change, first.paymentMethod], ['44000', '100000', '56000', 'cash'])
  assert.deepEqual(check(await cash(order, '50000', cashier)), first)
  assert.deepEqual(ledger(order), [['CAPTURE', 'cash', '44000', '100000']])
})

test('Tiền khách đưa: thiếu bị từ chối, đưa đủ thối 0, không nhập thì để trống', async () => {
  const order = await counter()
  for (const [tendered, code] of [['43999', 400], ['-1', 400], ['1e6', 400], ['1000000000', 400]]) check(await cash(order, tendered), code)
  assert.deepEqual(ledger(order), [])
  assert.equal(check(await cash(order, '44000')).change, '0')
  const plain = check(await cash(await counter()))
  assert.deepEqual([plain.tendered, plain.change], [null, null])
})

for (const [name, steps] of [['trước khi pha', []], ['sau khi giao món', ['PREPARING', 'READY', 'COMPLETED']]]) test('Thu tiền ' + name, async () => {
  const order = await counter()
  for (const step of steps) check(await prepare(order, step))
  assert.equal(check(await cash(order)).paymentStatus, 'PAID')
  if (!steps.length) check(await prepare(order, 'PREPARING'))
})

test('Hai nhân viên cùng thu bằng hai phương thức chỉ tạo một bút toán', async () => {
  const order = await counter()
  const results = await Promise.all([cash(order, '50000', cashier), transfer(order, owner), cash(order, '50000', cashier), transfer(order, owner)])
  assert.deepEqual(results.map(result => result.code).sort(), [0, 0, 409, 409])
  assert.equal(ledger(order).length, 1)
})

test('Chủ quán bấm thu và hủy nhiều lần cùng lúc: mọi lần đều nhận đúng kết quả đã ghi', async () => {
  for (let round = 0; round < 3; round++) {
    const order = await counter()
    const captures = await Promise.all(Array.from({ length: 6 }, () => cash(order, '50000', owner)))
    captures.forEach(result => assert.deepEqual(check(result), captures[0].data))
    const cancels = await Promise.all(Array.from({ length: 6 }, () => cancel(order, 'PAID', 'cash')))
    cancels.forEach(result => assert.deepEqual(check(result), cancels[0].data))
    assert.equal(ledger(order).length, 2)
  }
})

test('Chỉ báo đã hoàn khi nhân viên xác nhận đã trả tiền', async () => {
  const order = await counter({ quantity: 2 }); check(await transfer(order))
  const waiting = check(await cancel(order, 'PAID'))
  assert.deepEqual([waiting.paymentStatus, waiting.refundedAmount, waiting.refundMethod, waiting.refundedAt], ['REFUND_REVIEW', '0', null, null])
  assert.equal(ledger(order).length, 1, 'chưa ghi khoản hoàn')
  stock(order.item, 50)

  const done = check(await refund(order, 'bank_transfer'))
  assert.deepEqual([done.paymentStatus, done.refundedAmount, done.refundMethod], ['REFUNDED', '88000', 'bank_transfer']); assert.ok(done.refundedAt)
  assert.deepEqual(check(await refund(order, 'bank_transfer')), done)
  assert.deepEqual(check(await cancel(order, 'PAID')), done, 'gửi lại yêu cầu hủy trả trạng thái mới nhất')
  assert.match((await refund(order, 'cash')).msg, /đã được hoàn bằng chuyển khoản/)
  assert.deepEqual(ledger(order), [['CAPTURE', 'bank_transfer', '88000', '-'], ['REFUND', 'bank_transfer', '88000', '-']])
  stock(order.item, 50)
})

test('Khách chuyển khoản, quán trả lại tiền mặt: sổ ghi đúng cách đã trả', async () => {
  const order = move(await counter(), branch()); check(await transfer(order))
  assert.equal(check(await cancel(order, 'PAID', 'cash')).refundMethod, 'cash')
  const today = await shift(order.shopId, vietnamDay())
  assert.deepEqual([today.net, today.transfer.net], ['-44000', '44000'])
})

test('Mười lần ghi hoàn đồng thời chỉ tạo một bút toán', async () => {
  const order = await counter(); check(await cash(order)); check(await cancel(order, 'PAID'))
  const results = await Promise.all(Array.from({ length: 10 }, (_, i) => refund(order, i % 2 ? 'cash' : 'bank_transfer')))
  assert.equal(results.filter(result => result.code === 0).length, 5)
  results.forEach(result => assert.ok([0, 409].includes(result.code), result.msg))
  assert.equal(ledger(order).length, 2)
})

test('Từ chối ghi hoàn khi không có khoản cần hoàn, sai số tiền, sai quyền hoặc sai chi nhánh', async () => {
  const unpaid = await counter()
  check(await cancel(unpaid, 'UNPAID', 'cash'), 400)
  check(await refund(unpaid, 'cash'), 409)
  check(await cancel(unpaid, 'UNPAID')); check(await refund(unpaid, 'cash'), 409)

  const paid = await counter(); check(await cash(paid))
  check(await refund(paid, 'cash'), 409)
  check(await cancel(paid, 'PAID', 'alipay'), 400)
  check(await cancel(paid, 'PAID'))
  check(await act(paid, 'refund', { amount: '43000', refundMethod: 'cash' }), 409)
  check(await act(paid, 'refund', { amount: '44000' }), 400)
  check(await act(paid, 'delivery-refund', { amount: '44000', refundMethod: 'cash' }), 404)
  check(await refund(paid, 'cash', barista), 403)
  check(await refund(paid, 'cash', manager({ roleId: 91001, shop: SHOP + 1 })), 403)
  assert.equal(ledger(paid).length, 1)
  check(await refund(paid, 'cash', cashier))
})

test('VietQR không hoàn tại quầy, vẫn chờ kết quả đối soát', async () => {
  const order = await qr()
  check(await app('POST', '/store/table/orders/vietqr', { body: { orderId: order.orderId, requestId: order.requestId } }))
  check(await vietQrWebhook({ orderCode: String(order.id), linkId: 'SIM-' + order.id, reference: uid(), receiver: 'SIM-SHOP-' + SHOP, amount: order.total, currency: 'VND' }))
  check(await cancel(order, 'PAID', 'cash'), 400)
  assert.equal(check(await cancel(order, 'PAID')).paymentStatus, 'REFUND_REVIEW')
  check(await refund(order, 'bank_transfer'), 409)
  assert.deepEqual(ledger(order), [])
})

test('Hoàn sang ngày hôm sau tính vào ngày hoàn theo giờ Việt Nam', async () => {
  const order = move(await counter(), branch()); check(await cash(order))
  const [yesterday, today] = [vietnamDay(-1), vietnamDay()]
  sql(`UPDATE yshop_store_guest_cash_ledger SET occurred_at='${yesterday} 23:59:30' WHERE order_id=${order.id};
    UPDATE yshop_store_order SET pay_time='${yesterday} 23:59:30', create_time='${yesterday} 23:50:00' WHERE id=${order.id}`)
  check(await cancel(order, 'PAID'))
  assert.equal((await shift(order.shopId, today)).refundCount, 0, 'hủy chưa phải là hoàn')
  const { refundedAt } = check(await refund(order, 'cash'))
  assert.equal(one(`SELECT DATE(occurred_at) FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id} AND event_type='REFUND'`), today)
  assert.ok(Math.abs(new Date(refundedAt).getTime() - Date.now()) < 5 * 60_000, String(refundedAt))
  const read = async day => { const { gross, refund, net } = await shift(order.shopId, day); return [gross, refund, net] }
  assert.deepEqual(await read(yesterday), ['44000', '0', '44000'])
  assert.deepEqual(await read(today), ['0', '44000', '-44000'])
  assert.deepEqual((await get('dashboard', { shopId: order.shopId })).revenue.slice(-2).map(day => day.net), ['44000', '-44000'])
})

test('Hủy đơn có món đã đổi tùy chọn vẫn hoàn tiền được và báo chưa trả tồn', async () => {
  const kept = product(); const changed = product(); const at = table()
  const order = { ...await tableOrder({ items: [{ item: kept }, { item: changed }], at }), shopId: SHOP }; check(order)
  check(await cash(order))
  sql(`UPDATE yshop_store_product_attr_value SET sku='L' WHERE product_id=${changed.id}`)
  const result = check(await cancel(order, 'PAID', 'cash'))
  assert.deepEqual([result.paymentStatus, result.restocked], ['REFUNDED', false])
  stock(kept, 49)
  assert.equal(num(`SELECT stock FROM yshop_store_product WHERE id=${changed.id}`), 49)
})

test('Ghi chú của từng ly lên đúng tem', async () => {
  const item = product(); const lines = [['Ít đá', 1], [undefined, 2], ['Không đường, thêm ống hút', 1]]
  const order = check(await admin('POST', base + 'counter-create', { token: cashier, body: { shopId: SHOP, serviceMode: 'PICKUP', requestId: uid(), expectedTotal: '120000',
    items: lines.map(([note, quantity]) => ({ productId: item.id, sku: item.sku, quantity, ...(note ? { note } : {}) })) } }))
  check(await prepare(order, 'PREPARING'))
  const jobs = []
  for (let pageNo = 1; ; pageNo++) {
    const { list, total } = await get('guest-label-queue', { shopId: SHOP, pageNo, pageSize: 100 })
    jobs.push(...list.filter(job => job.orderId === order.id)); if (pageNo * 100 >= total) break
  }
  assert.deepEqual(jobs.sort((a, b) => a.cupNumber - b.cupNumber).map(job => [job.cupNumber, job.tableLabel, job.note]),
    [[1, 'Mang đi', 'Ít đá'], [2, 'Mang đi', null], [3, 'Mang đi', null], [4, 'Mang đi', 'Không đường, thêm ống hút']])
})

test('Kịch bản một ca: đơn, tem, sổ, ca, tổng quan và Excel khớp nhau theo nguồn đơn', async () => {
  const shopId = branch()
  const first = move(await qr(), shopId); const pickup = move(await counter(), shopId); const seated = move(await counter({ price: 40000, mode: 'DINE_IN' }), shopId)
  check(await cash(first)); check(await prepare(first, 'PREPARING')); check(await prepare(pickup, 'PREPARING'))
  assert.equal(check(await cash(pickup, '100000')).change, '56000')
  check(await transfer(seated)); check(await cancel(seated, 'PAID', 'bank_transfer')); stock(seated.item, 50)
  check(await cash(pickup, '100000')); check(await cancel(seated, 'PAID', 'bank_transfer'))

  const today = await shift(shopId, vietnamDay())
  const totals = (gross, refund, captureCount, refundCount) => ({ gross: String(gross), refund: String(refund), net: String(gross - refund), captureCount, refundCount })
  const pick = ({ gross, refund, net, captureCount, refundCount }) => ({ gross, refund, net, captureCount, refundCount })
  assert.deepEqual(pick(today), totals(108000, 0, 2, 0))
  assert.deepEqual(today.transfer, totals(40000, 40000, 1, 1))
  assert.deepEqual(today.sources, [
    { source: 'QR', cash: totals(64000, 0, 1, 0), transfer: totals(0, 0, 0, 0) },
    { source: 'COUNTER', cash: totals(44000, 0, 1, 0), transfer: totals(40000, 40000, 1, 1) },
  ])
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_guest_label_job WHERE shop_id=${shopId}`), 3)
  const board = await get('dashboard', { shopId })
  assert.deepEqual([board.today.orders, board.today.cups, board.revenue.at(-1).net], [2, 3, '108000'])

  const idsOf = async query => (await history(shopId, query)).map(row => row.id)
  assert.deepEqual(await idsOf(), [seated.id, pickup.id, first.id])
  assert.deepEqual(await idsOf({ source: 'QR' }), [first.id]); assert.deepEqual(await idsOf({ source: 'COUNTER' }), [seated.id, pickup.id])

  const excel = async (path, query = {}) => {
    const response = await fetch(`${BASE}/admin-api${base}${path}/export-excel?${new URLSearchParams({ shopId, ...query })}`, { headers: { Authorization: 'Bearer ' + owner } })
    return xlsxRows(Buffer.from(await response.arrayBuffer()))
  }
  const rows = await excel('desk-history')
  assert.deepEqual(rows.map(row => [row['Mã đơn'], row['Nơi nhận'], row['Nguồn đơn'], row['Số tiền phải trả (₫)'], row['Trạng thái thanh toán'], row['Phương thức thanh toán'], row['Đã hoàn (₫)'], row['Phương thức hoàn'], row['Giờ hoàn tiền'] !== '']), [
    [seated.orderId, seated.at.label, 'Nhân viên nhập', 40000, 'Đã hoàn tiền', 'Chuyển khoản', 40000, 'Chuyển khoản', true],
    [pickup.orderId, 'Mang đi', 'Nhân viên nhập', 44000, 'Đã thanh toán', 'Tiền mặt', '', '', false],
    [first.orderId, first.at.label, 'Khách quét QR', 64000, 'Đã thanh toán', 'Tiền mặt', '', '', false],
  ])
  assert.deepEqual((await excel('desk-history', { source: 'COUNTER' })).length, 2)
  assert.deepEqual((await excel('guest-history')).map(row => row['Mã đơn']), [first.orderId], 'tệp riêng của đơn QR giữ nguyên phạm vi')
})

test('Xuất Excel toàn quầy cần quyền xuất và đúng chi nhánh', async () => {
  for (const token of [cashier, barista]) check(await admin('GET', `${base}desk-history/export-excel?shopId=${SHOP}`, { token }), 403)
  check(await admin('GET', `${base}desk-history/export-excel`, { token: owner }), 400)
  check(await admin('GET', `${base}guest-history?shopId=${SHOP}&source=KHAC&pageNo=1&pageSize=1`, { token: owner }), 400)
})
