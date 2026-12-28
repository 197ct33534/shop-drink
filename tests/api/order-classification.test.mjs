// Phân loại đơn (POS-06): bốn loại đơn vãng lai và một đơn thành viên, mỗi đơn chỉ xuất hiện đúng màn của nó.
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { BASE, SHOP, admin, app, staff, member, product, table, tableOrder, sql, one, num, uid, stockOf, xlsxRows } from './lib.mjs'

const owner = await staff('admin')
const base = '/order/store-order/'
const check = (result, code = 0) => { assert.equal(result.code, code, `${result.msg} (cần ${code})`); return result.data }
const list = async (kind, shop, query = {}) =>
  check(await admin('GET', `${base}guest-${kind}?${new URLSearchParams({ shopId: shop, pageNo: 1, pageSize: 50, ...query })}`, { token: owner })).list
const act = (order, action, body = {}) => admin('PUT', base + 'guest-' + action, { token: owner, body: { id: order.id, shopId: order.shop, ...body } })
const dashboard = async shop => check(await admin('GET', base + 'dashboard?shopId=' + shop, { token: owner }))
const ids = rows => rows.map(row => row.id).sort((a, b) => a - b)
const same = (rows, orders, message) => assert.deepEqual(ids(rows), ids(orders), message)
const kind = order => sql(`SELECT order_source,service_mode FROM yshop_store_order WHERE id=${order.id}`)[0]

/** Chỉ chi nhánh mẫu nhận đơn, nên đặt ở đó rồi chuyển đơn, bàn và món sang chi nhánh riêng của test. */
function branch() {
  const id = product().id
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${id},'QA ${id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,'' FROM yshop_store_shop WHERE id=${SHOP}`)
  return id
}
function move(order, shop) {
  sql(`UPDATE yshop_store_order SET shop_id=${shop} WHERE id=${order.id}; UPDATE yshop_store_product SET shop_id=${shop} WHERE id=${order.item.id};
    UPDATE yshop_store_table SET shop_id=${shop} WHERE id=${order.at?.id ?? 0}`)
  return { ...order, shop }
}
async function qr(shop, { quantity = 1, at } = {}) {
  const item = product({ price: 32000 })
  const order = await tableOrder({ items: [{ item, quantity }], at }); check(order)
  return move({ ...order, item }, shop)
}
/** Đơn nhân viên nhập, dựng từ đơn QR để còn giữ khóa biên nhận của khách. API tạo đơn được thử ở counter-order.test.mjs. */
async function counter(shop, mode, options) {
  const order = await qr(shop, options)
  sql(`UPDATE yshop_store_order SET order_source='COUNTER', service_mode='${mode}', counter_actor_id=1,
    counter_request_key=SHA2('${uid()}',256), counter_request_hash=guest_request_hash, guest_request_hash=NULL
    ${mode === 'PICKUP' ? ", order_type='takein', guest_table_id=NULL, guest_table_label=NULL" : ''} WHERE id=${order.id}`)
  return order
}
async function delivery(shop) {
  const item = product({ price: 35000 }); const requestId = uid()
  const { orderId } = check(await app('POST', '/store/delivery/orders', { body: { shopId: SHOP, destinationId: 'vn-pilot-boundary',
    requestId, expectedTotal: '50000', items: [{ productId: item.id, sku: item.sku, quantity: 1 }] } }))
  return move({ orderId, requestId, item, total: '50000', id: num(`SELECT id FROM yshop_store_order WHERE order_id='${orderId}'`) }, shop)
}
function memberOrder(shop) {
  const orderId = uid()
  sql(`INSERT INTO yshop_store_order (order_id,shop_id,uid,pay_type,order_type,mark,cost,pay_price,paid,pay_time,create_time)
    VALUES ('${orderId}',${shop},${member().id},'cash','takein','',0,70000,1,NOW(),NOW())`)
  return { orderId, shop, id: num(`SELECT id FROM yshop_store_order WHERE order_id='${orderId}'`) }
}
async function exported(kindOfList, shop) {
  const response = await fetch(`${BASE}/admin-api${base}${kindOfList}/export-excel?shopId=${shop}`, { headers: { Authorization: 'Bearer ' + owner } })
  return xlsxRows(Buffer.from(await response.arrayBuffer())).map(row => row['Mã đơn'])
}

test('Đơn QR và đơn giao hàng mới ghi rõ nguồn và cách phục vụ', async () => {
  const shop = branch()
  assert.deepEqual(kind(await qr(shop)), ['QR', 'DINE_IN'])
  assert.deepEqual(kind(await delivery(shop)), ['WEB', 'DELIVERY'])
})

test('Mỗi loại đơn xuất hiện đúng một lần, đúng màn, đơn thành viên không lẫn vào', async () => {
  const shop = branch(); const at = table()
  const qrOrder = await qr(shop, { at }); const seated = await counter(shop, 'DINE_IN'); const pickup = await counter(shop, 'PICKUP')
  const delivered = await delivery(shop); memberOrder(shop)
  const atCounter = [qrOrder, seated, pickup]
  for (const view of ['history', 'unpaid', 'queue']) same(await list(view, shop), atCounter, view)
  same(await list('delivery-history', shop), [delivered])
  same(await list('history', shop, { tableId: at.id }), [qrOrder], 'lọc theo bàn')

  const rows = new Map((await list('history', shop)).map(row => [row.id, row]))
  const read = ({ id }) => { const { tableId, tableLabel, orderSource, serviceMode } = rows.get(id); return [tableId, tableLabel, orderSource, serviceMode] }
  assert.deepEqual(read(qrOrder), [at.id, at.label, 'QR', 'DINE_IN'])
  assert.deepEqual(read(seated), [seated.at.id, seated.at.label, 'COUNTER', 'DINE_IN'])
  assert.deepEqual(read(pickup), [null, 'Mang đi', 'COUNTER', 'PICKUP'])

  assert.deepEqual(await exported('guest-history', shop), [qrOrder.orderId], 'tệp QR chỉ có đơn QR')
  assert.deepEqual(await exported('guest-delivery-history', shop), [delivered.orderId])

  assert.equal((await dashboard(shop)).queue.pending, 3)
  for (const order of atCounter) check(await act(order, 'cash', { amount: order.total }))
  check(await act(delivered, 'delivery-cash', { amount: delivered.total }))
  assert.deepEqual((({ today, revenue }) => [today.orders, today.cups, revenue.at(-1).net])(await dashboard(shop)), [4, 4, '146000'])
})

test('Biên nhận và VietQR của khách không mở được đơn nhân viên nhập, kể cả khi trùng khóa', async () => {
  const shop = branch()
  for (const order of [await counter(shop, 'DINE_IN'), await counter(shop, 'PICKUP')]) {
    const body = { orderId: order.orderId, requestId: order.requestId }
    for (const path of ['table/orders/receipt', 'delivery/orders/receipt', 'table/orders/vietqr', 'delivery/orders/vietqr']) {
      check(await app('POST', '/store/' + path, { body }), 404)
    }
  }
})

test('Đơn mang đi pha, in tem, thu, hoàn như đơn quầy và bị từ chối ở luồng giao hàng', async () => {
  const shop = branch(); const order = await counter(shop, 'PICKUP', { quantity: 2 })
  check(await act(order, 'delivery-prepare', { preparationStatus: 'PREPARING' }), 404)
  check(await act(order, 'delivery-cash', { amount: order.total }), 404)
  check(await act(order, 'prepare', { preparationStatus: 'PREPARING' }))
  const labels = await list('label-queue', shop)
  assert.deepEqual(labels.map(label => [label.tableLabel, label.cupNumber, label.totalCups]), [['Mang đi', 1, 2], ['Mang đi', 2, 2]])
  check(await act(order, 'cash', { amount: order.total }))
  const refund = { reason: 'Khách đổi ý', expectedPaymentStatus: 'PAID', expectedPreparationStatus: 'PREPARING', refundMethod: 'cash' }
  check(await act(order, 'delivery-cancel', refund), 404)
  assert.equal(check(await act(order, 'cancel', refund)).refundedAmount, '64000')
  assert.deepEqual(await list('label-queue', shop), [])
})

test('Hủy đơn mang đi chưa pha, chưa thu thì trả lại tồn kho', async () => {
  const order = await counter(branch(), 'PICKUP', { quantity: 2 }); const before = stockOf(order.item)
  check(await act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus: 'UNPAID', expectedPreparationStatus: 'PENDING' }))
  assert.deepEqual(stockOf(order.item), { product: before.product + 2, sku: before.sku + 2 })
})

test('Khóa yêu cầu tại quầy là duy nhất trong một chi nhánh, chi nhánh khác dùng lại được', async () => {
  const [shop, other] = [branch(), branch()]
  const [first, second, elsewhere] = [await counter(shop, 'PICKUP'), await counter(shop, 'PICKUP'), await counter(other, 'PICKUP')]
  const reuse = order => sql(`UPDATE yshop_store_order SET counter_request_key='${one(`SELECT counter_request_key FROM yshop_store_order WHERE id=${first.id}`)}' WHERE id=${order.id}`)
  assert.throws(() => reuse(second), /uq_counter_request/)
  reuse(elsewhere)
})

test('Nâng cấp chỉ phân loại đơn cũ đủ dấu hiệu, trước và sau vẫn hiện như nhau', async () => {
  const shop = branch()
  const table = await qr(shop); const incomplete = await qr(shop); const historic = await qr(shop)
  const delivered = await delivery(shop); const byMember = memberOrder(shop)
  const all = [table, incomplete, historic, delivered, byMember].map(order => order.id)
  sql(`UPDATE yshop_store_order SET order_source=NULL, service_mode=NULL, update_time='2026-01-02 03:04:05' WHERE id IN (${all});
    UPDATE yshop_store_order SET guest_request_key=NULL WHERE id=${incomplete.id}; UPDATE yshop_store_order SET currency=NULL WHERE id=${historic.id}`)
  const views = async () => [ids(await list('history', shop)), ids(await list('queue', shop)), ids(await list('delivery-history', shop)), await exported('guest-history', shop), await dashboard(shop)]
  const before = await views()
  assert.deepEqual(before[0], ids([table, incomplete, historic]))
  const backfill = readFileSync(new URL('../../yshop-drink-boot3/sql/pos-06-counter-order.sql', import.meta.url), 'utf8')
    .replace(/\r/g, '').split(/^(?=UPDATE )/m).slice(1).map(update => update.replace('WHERE ', `WHERE id IN (${all}) AND `)).join('\n')
  assert.equal(backfill.match(/^UPDATE /gm).length, 2)
  for (let run = 0; run < 2; run++) {
    sql(backfill)
    assert.deepEqual([table, incomplete, historic, delivered, byMember].map(kind),
      [['QR', 'DINE_IN'], ['NULL', 'NULL'], ['NULL', 'NULL'], ['WEB', 'DELIVERY'], ['NULL', 'NULL']])
  }
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_order WHERE id IN (${all}) AND update_time='2026-01-02 03:04:05'`), 5)
  assert.deepEqual(await views(), before)
})
