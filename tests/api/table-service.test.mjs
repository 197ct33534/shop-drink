// Sơ đồ bàn (BAN-01), chuyển, gộp, dọn bàn và thu chung (BAN-02).
import test from 'node:test'
import assert from 'node:assert/strict'
import { BASE, SHOP, admin, app, staff, manager, product, table, tableOrder, sql, one, num, uid, stockOf, xlsxRows } from './lib.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const base = '/order/store-order/'
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const get = async (path, query, token = owner) => admin('GET', `${base}${path}?${new URLSearchParams(query)}`, { token })
const post = (path, body, token = owner) => admin('POST', base + path, { token, body })
const act = (order, action, body, token = owner) => admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: order.shopId ?? SHOP, ...body } })
const cash = (order, tendered) => act(order, 'cash', { amount: order.total, tendered })
const serve = async order => { for (const preparationStatus of ['PREPARING', 'READY', 'COMPLETED']) check(await act(order, 'prepare', { preparationStatus })) }
const cancel = (order, expectedPaymentStatus = 'UNPAID', refundMethod, expectedPreparationStatus = 'PENDING') =>
  act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus, expectedPreparationStatus, refundMethod })
const shopOf = at => at.shopId ?? SHOP
const detail = async at => check(await get('desk-tables/detail', { shopId: shopOf(at), tableId: at.id }))
const status = async at => { const { table: t } = await detail(at); return [t.state, t.orderCount, t.unservedOrders, t.unpaidOrders, t.due] }
const EMPTY = ['EMPTY', 0, 0, 0, '0']
const ids = rows => rows.map(row => row.id)
const move = (from, to, seen, { orders, merge, requestId = uid(), token } = {}) => post('desk-tables/move', { shopId: shopOf(from), fromTableId: from.id,
  toTableId: to.id, seenOrderIds: ids(seen), orderIds: orders && ids(orders), merge, requestId }, token)
const clear = (at, seen, token) => post('desk-tables/clear', { shopId: shopOf(at), tableId: at.id, seenOrderIds: ids(seen) }, token)
const sum = orders => String(orders.reduce((total, order) => total + Number(order.total), 0))
const collect = (at, orders, { method = 'cash', amount = sum(orders), tendered, requestId = uid(), token } = {}) =>
  post('desk-tables/collect', { shopId: shopOf(at), tableId: at.id, orderIds: ids(orders), amount, tendered, method, requestId }, token)
const ledger = orders => sql(`SELECT order_id,method,CAST(amount AS UNSIGNED),IFNULL(tendered,'-'),IFNULL(table_payment_id,'-') FROM yshop_store_guest_cash_ledger
  WHERE order_id IN (${ids(orders)}) ORDER BY order_id,id`)
const moveLog = order => sql(`SELECT kind,from_table_id,to_table_id FROM yshop_store_table_move_log WHERE order_id=${order.id} ORDER BY id`)

async function qr(at, { price = 32000, quantity = 1, item = product({ price }) } = {}) {
  const order = await tableOrder({ items: [{ item, quantity }], at }); check(order)
  return { ...order, item }
}
async function counter(at, { price = 44000 } = {}) {
  const item = product({ price })
  const order = check(await post('counter-create', { shopId: SHOP, serviceMode: at ? 'DINE_IN' : 'PICKUP', tableId: at?.id,
    items: [{ productId: item.id, sku: item.sku, quantity: 1 }], requestId: uid(), expectedTotal: String(price) }, cashier))
  return { ...order, item }
}
function branch() {
  const id = product().id
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${id},'QA ${id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,'' FROM yshop_store_shop WHERE id=${SHOP}`)
  return id
}
/** Chỉ chi nhánh mẫu nhận đơn, nên đặt ở đó rồi đưa cả bàn và đơn sang chi nhánh riêng của test. */
function relocate(shopId, tables, orders) {
  sql(`UPDATE yshop_store_table SET shop_id=${shopId} WHERE id IN (${ids(tables)}); UPDATE yshop_store_order SET shop_id=${shopId} WHERE id IN (${ids(orders)});
    UPDATE yshop_store_product SET shop_id=${shopId} WHERE id IN (${orders.map(order => order.item.id)})`)
  tables.forEach(at => { at.shopId = shopId }); orders.forEach(order => { order.shopId = shopId })
}

test('Trạng thái bàn đi từ trống, đang phục vụ, còn tiền chưa thu, chờ dọn rồi về trống', async () => {
  const at = table(); assert.deepEqual(await status(at), EMPTY)
  const first = await qr(at); assert.deepEqual(await status(at), ['SERVING', 1, 1, 1, '32000'])
  const second = await counter(at)
  assert.deepEqual(await status(at), ['SERVING', 2, 2, 2, '76000'], 'gọi thêm món cộng vào cùng bàn')
  await serve(first); check(await clear(at, [first, second]), 409)
  await serve(second); assert.deepEqual(await status(at), ['UNPAID', 2, 0, 2, '76000'])
  check(await cash(first)); assert.deepEqual(await status(at), ['UNPAID', 2, 0, 1, '44000'])
  check(await clear(at, [first, second]), 409)
  check(await cash(second)); assert.deepEqual(await status(at), ['AWAITING_CLEAR', 2, 0, 0, '0'])
  check(await clear(at, [first]), 409)
  check(await clear(at, [first, second], cashier)); assert.deepEqual(await status(at), EMPTY)
  check(await clear(at, [first, second]))
  assert.equal(one(`SELECT cleared_by=(SELECT id FROM system_users WHERE username='vncashier') FROM yshop_store_table WHERE id=${at.id}`), '1')
  const next = await qr(at); check(await cash(next)); await serve(next)
  assert.deepEqual(await status(at), ['AWAITING_CLEAR', 1, 0, 0, '0'], 'khách mới sau lần dọn vẫn giữ bàn')
})

test('Khách trả trước khi nhận món thì bàn không trống', async () => {
  const at = table(); const order = await qr(at); check(await cash(order))
  assert.deepEqual(await status(at), ['SERVING', 1, 1, 0, '0'])
  check(await clear(at, [order]), 409)
  const map = check(await get('desk-tables', { shopId: SHOP }, barista))
  const row = map.find(item => item.id === at.id)
  assert.deepEqual([row.label, row.state, row.orderCount, row.enabled], [at.label, 'SERVING', 1, true]); assert.ok(row.since)
})

test('Đơn đã hủy không giữ bàn, kể cả khi còn chờ hoàn tiền', async () => {
  const at = table(); const [a, b] = [await qr(at), await qr(at)]
  check(await cancel(a)); check(await cash(b)); check(await cancel(b, 'PAID'))
  assert.deepEqual(await status(at), EMPTY)
})

test('Quên dọn: đơn xong từ hôm trước tự trả bàn, đơn chưa thu hoặc chưa giao vẫn giữ', async () => {
  const at = table(); const [done, owed, waiting] = [await qr(at), await qr(at), await qr(at)]
  check(await cash(done)); await serve(done); await serve(owed); check(await cash(waiting))
  sql(`UPDATE yshop_store_order SET create_time=create_time-INTERVAL 1 DAY,update_time=update_time-INTERVAL 1 DAY WHERE id IN (${ids([done, owed, waiting])})`)
  assert.deepEqual(ids((await detail(at)).orders), ids([owed, waiting]))
})

test('Bàn đã tắt vẫn hiện khi còn khách, không hiện khi trống, không nhận đơn chuyển tới', async () => {
  const [busy, idle, to] = [table(), table(), table()]; const order = await qr(busy)
  sql(`UPDATE yshop_store_table SET enabled=0 WHERE id IN (${ids([busy, idle])})`)
  const map = check(await get('desk-tables', { shopId: SHOP }))
  assert.deepEqual([busy, idle].map(at => map.find(row => row.id === at.id)?.enabled), [false, undefined])
  check(await move(busy, idle, [order]), 409)
  check(await move(busy, to, [order]))
})

test('Chuyển bàn: quầy, tem mới và phiếu theo bàn mới, biên nhận H5 và tệp QR giữ bàn gốc', async () => {
  const [from, to] = [table(), table()]; const labeled = await qr(from, { quantity: 2 }); const order = await qr(from)
  check(await act(labeled, 'prepare', { preparationStatus: 'PREPARING' }))
  const receipt = async item => check(await app('POST', '/store/table/orders/receipt', { body: { orderId: item.orderId, requestId: item.requestId } }))
  const before = await receipt(order)
  const moved = check(await move(from, to, [labeled, order], { token: cashier }))
  assert.deepEqual([moved.kind, moved.fromLabel, moved.toLabel, moved.orderIds], ['MOVE', from.label, to.label, ids([labeled, order])])
  assert.deepEqual([await status(from), await status(to)], [EMPTY, ['SERVING', 2, 2, 2, '96000']])
  assert.deepEqual(sql(`SELECT guest_table_id,guest_table_label,serving_table_id FROM yshop_store_order WHERE id=${order.id}`), [[String(from.id), from.label, String(to.id)]])
  assert.deepEqual(sql(`SELECT kind,from_table_label,to_table_label,actor_id=(SELECT id FROM system_users WHERE username='vncashier'),ABS(TIMESTAMPDIFF(SECOND,moved_at,NOW()))<60
    FROM yshop_store_table_move_log WHERE order_id=${order.id}`), [['MOVE', from.label, to.label, '1', '1']])
  const view = await detail(to)
  assert.deepEqual(view.orders.map(row => [row.tableId, row.tableLabel, row.originalTableLabel]), [[to.id, to.label, from.label], [to.id, to.label, from.label]])
  assert.deepEqual(view.moves.map(row => [row.orderId, row.fromLabel, row.toLabel, !!row.actor]), ids([labeled, order]).map(id => [id, from.label, to.label, true]))

  // Danh sách, hàng chờ và tệp toàn quầy lọc theo bàn đang phục vụ. Tệp riêng của đơn QR theo bàn gốc.
  for (const path of ['guest-queue', 'guest-unpaid', 'guest-history']) {
    const at = async place => ids(check(await get(path, { shopId: SHOP, tableId: place.id, pageNo: 1, pageSize: 10 })).list).sort()
    assert.deepEqual([await at(from), await at(to)], [[], ids([labeled, order]).sort()], path)
  }
  const excel = async (path, place) => xlsxRows(Buffer.from(await (await fetch(`${BASE}/admin-api${base}${path}/export-excel?shopId=${SHOP}&tableId=${place.id}`,
    { headers: { Authorization: 'Bearer ' + owner } })).arrayBuffer()))
  assert.deepEqual((await excel('desk-history', to)).map(row => row['Nơi nhận']), [to.label, to.label])
  assert.deepEqual([(await excel('desk-history', from)).length, (await excel('guest-history', to)).length], [0, 0])
  assert.equal((await excel('guest-history', from)).filter(row => Object.values(row).includes(from.label)).length, 2)

  // Pha, tem, phiếu, thu và hủy sau khi chuyển vẫn như thường.
  check(await act(order, 'prepare', { preparationStatus: 'PREPARING' }))
  const labels = item => sql(`SELECT DISTINCT table_label FROM yshop_store_guest_label_job WHERE order_id=${item.id}`)
  assert.deepEqual([labels(labeled), labels(order)], [[[from.label]], [[to.label]]], 'tem đã tạo giữ nguyên, tem mới theo bàn mới')
  assert.equal(check(await post('order-slip/print', { id: order.id, shopId: SHOP })).place, to.label)
  assert.deepEqual(await receipt(order), { ...before, preparationStatus: 'PREPARING' }, 'biên nhận của khách không đổi')
  const { data: again } = await app('POST', '/store/table/orders', { body: order.body })
  assert.equal(again.orderId, order.orderId, 'khách gửi lại vẫn ra đơn cũ')
  check(await cash(labeled, '100000')); check(await cash(order)); check(await cancel(order, 'PAID', 'cash', 'PREPARING'))
  assert.deepEqual(await status(to), ['SERVING', 1, 1, 0, '0'])
  const late = await qr(from); assert.deepEqual([(await status(from))[1], late.orderId !== order.orderId], [1, true], 'đơn đặt sau ở mã QR cũ nằm ở bàn cũ')
})

test('Chưa pha mà chuyển rồi hủy vẫn trả tồn', async () => {
  const [from, to] = [table(), table()]; const order = await qr(from, { quantity: 3 })
  check(await move(from, to, [order])); check(await cancel(order))
  assert.deepEqual([stockOf(order.item), await status(to)], [{ product: 50, sku: 50 }, EMPTY])
})

test('Chuyển một số đơn, rồi về lại bàn gốc', async () => {
  const [from, to] = [table(), table()]; const [a, b] = [await qr(from), await counter(from)]
  check(await move(from, to, [a, b], { orders: [b] }))
  assert.deepEqual([ids((await detail(from)).orders), ids((await detail(to)).orders)], [[a.id], [b.id]])
  check(await move(to, from, [b]), 409)
  check(await move(to, from, [b], { merge: true }))
  assert.deepEqual(sql(`SELECT serving_table_id,serving_table_label FROM yshop_store_order WHERE id=${b.id}`), [['NULL', 'NULL']])
  const back = (await detail(from)).orders; assert.deepEqual([ids(back), back[1].originalTableLabel], [ids([a, b]), undefined])
  assert.deepEqual(moveLog(b), [['MOVE', String(from.id), String(to.id)], ['MERGE', String(to.id), String(from.id)]])
})

test('Gộp bàn cần xác nhận, thu chung vẫn truy ra từng đơn gốc', async () => {
  const [from, to] = [table(), table()]; const [a, b] = [await qr(from), await counter(to)]
  const refused = await move(from, to, [a]); check(refused, 409); assert.match(refused.msg, /Xác nhận gộp bàn/)
  assert.deepEqual([await status(from), moveLog(a)], [['SERVING', 1, 1, 1, '32000'], []])
  assert.equal(check(await move(from, to, [a], { merge: true })).kind, 'MERGE')
  const paid = check(await collect(to, [a, b], { tendered: '100000', token: cashier }))
  assert.deepEqual([paid.amount, paid.tendered, paid.change, paid.paymentMethod, paid.orders],
    ['76000', '100000', '24000', 'cash', [{ orderId: a.id, amount: '32000' }, { orderId: b.id, amount: '44000' }]])
  assert.deepEqual(ledger([a, b]), [[String(a.id), 'cash', '32000', '-', String(paid.id)], [String(b.id), 'cash', '44000', '-', String(paid.id)]])
  assert.deepEqual(await status(to), ['SERVING', 2, 2, 0, '0'])
  assert.equal(one(`SELECT guest_table_label FROM yshop_store_order WHERE id=${a.id}`), from.label)
  const slip = check(await post('order-slip/print', { id: a.id, shopId: SHOP }))
  assert.deepEqual([slip.kind, slip.total, slip.tendered, slip.change, slip.paymentMethod], ['PAID', '32000', null, null, 'cash'])
})

test('Đơn đã xong được chuyển tới bàn vừa dọn vẫn giữ bàn mới', async () => {
  const [from, to] = [table(), table()]; const old = await qr(from)
  const gone = await qr(to); check(await cash(gone)); await serve(gone); check(await clear(to, [gone]))
  check(await cash(old)); await serve(old)
  assert.ok(old.id < gone.id); check(await move(from, to, [old]))
  assert.deepEqual([await status(from), await status(to)], [EMPTY, ['AWAITING_CLEAR', 1, 0, 0, '0']])
  check(await clear(to, [old])); assert.deepEqual(await status(to), EMPTY)
})

test('Từ chối chuyển: danh sách đã cũ, đơn không ở bàn, đơn mang đi, cùng bàn, thiếu dữ liệu', async () => {
  const [from, to] = [table(), table()]; const [a, b] = [await qr(from), await qr(from)]; const pickup = await counter(); const elsewhere = await qr(table())
  check(await move(from, to, [a]), 409)
  check(await move(from, to, [a, b, pickup]), 409); check(await move(from, to, [a, b, elsewhere]), 409)
  check(await move(from, to, [a, b], { orders: [pickup] }), 400)
  check(await move(from, from, [a, b]), 400); check(await move(from, to, []), 400); check(await move(from, to, [a, b], { requestId: 'ngan' }), 400)
  check(await move(from, { id: 999999999 }, [a, b]), 404)
  check(await cancel(b)); check(await move(from, to, [a, b]), 409)
  assert.deepEqual([await status(from), await status(to), moveLog(a), moveLog(pickup)], [['SERVING', 1, 1, 1, '32000'], EMPTY, [], []])
  assert.equal(one(`SELECT serving_table_id FROM yshop_store_order WHERE id=${pickup.id}`), 'NULL')
})

test('Gửi lại cùng khóa trả kết quả cũ, đổi nội dung thì xung đột', async () => {
  const [from, to, other] = [table(), table(), table()]; const order = await qr(from); const requestId = uid()
  const first = check(await move(from, to, [order], { requestId }))
  sql(`UPDATE yshop_store_table SET enabled=0 WHERE id=${to.id}`)
  assert.deepEqual(check(await move(from, to, [order], { requestId })), first)
  check(await move(from, other, [order], { requestId }), 409)
  assert.equal(moveLog(order).length, 1)
})

test('Hai người cùng chuyển một bàn chỉ một thao tác được nhận', async () => {
  const from = table(); const targets = Array.from({ length: 6 }, () => table()); const orders = [await qr(from), await qr(from)]
  const results = await Promise.all(targets.map(to => move(from, to, orders)))
  assert.deepEqual(results.map(result => result.code).sort(), [0, 409, 409, 409, 409, 409])
  const winner = targets[results.findIndex(result => result.code === 0)]
  assert.deepEqual([await status(from), ids((await detail(winner)).orders), moveLog(orders[0]).length], [EMPTY, ids(orders), 1])
})

test('Gửi lặp cùng lúc chỉ chuyển một lần', async () => {
  const [from, to] = [table(), table()]; const order = await qr(from); const requestId = uid()
  const results = await Promise.all(Array.from({ length: 6 }, () => move(from, to, [order], { requestId })))
  results.forEach(result => assert.deepEqual(check(result), results[0].data)); assert.equal(moveLog(order).length, 1)
})

test('Hai bàn chuyển ngược chiều cùng lúc không khóa chéo và không mất đơn', async () => {
  const [a, b] = [table(), table()]; const [x, y] = [await qr(a), await qr(b)]
  const results = await Promise.all([move(a, b, [x], { merge: true }), move(b, a, [y], { merge: true })])
  assert.deepEqual(results.map(result => result.code).sort(), [0, 409])
  const winner = results[0].code === 0 ? b : a
  assert.deepEqual(ids((await detail(winner)).orders), ids([x, y])); assert.deepEqual(await status(winner === a ? b : a), EMPTY)
})

test('Chuyển bàn đúng lúc khách đặt thêm qua QR: hoặc bị từ chối, hoặc đơn mới nằm lại bàn cũ', async () => {
  for (let round = 0; round < 6; round++) {
    const [from, to] = [table(), table()]; const first = await qr(from); const item = product()
    const wait = ms => new Promise(done => setTimeout(done, ms))
    const [result, added] = await Promise.all([wait(round * 4).then(() => move(from, to, [first])), tableOrder({ items: [{ item }], at: from })])
    check(added); const moved = result.code === 0; if (!moved) check(result, 409)
    assert.deepEqual([ids((await detail(from)).orders), ids((await detail(to)).orders)], moved ? [[added.id], [first.id]] : [ids([first, added]), []])
  }
})

test('Dọn bàn đúng lúc khách đặt thêm: đơn mới không bao giờ mất khỏi sơ đồ', async () => {
  for (let round = 0; round < 6; round++) {
    const at = table(); const first = await qr(at); check(await cash(first)); await serve(first); const item = product()
    const [result, added] = await Promise.all([clear(at, [first]), tableOrder({ items: [{ item }], at })])
    check(added); if (result.code !== 0) check(result, 409)
    assert.deepEqual(ids((await detail(at)).orders), result.code === 0 ? [added.id] : ids([first, added]))
    check(await cash(added)); await serve(added); assert.equal((await status(at))[0], 'AWAITING_CLEAR')
  }
})

test('Thu chung: tổng, tiền khách đưa và phương thức phải đúng, sai một đơn thì không đơn nào được ghi', async () => {
  const at = table(); const [a, b, c] = [await qr(at), await qr(at), await qr(at)]; const outside = await qr(table()); const pickup = await counter()
  check(await collect(at, [a, b], { amount: '63999' }), 409); check(await collect(at, [a, b], { tendered: '63999' }), 400)
  check(await collect(at, [a, b], { method: 'vietqr_simulated' }), 400); check(await collect(at, [], { amount: '0' }), 400)
  check(await collect(at, [a, outside]), 409); check(await collect(at, [a, pickup]), 409)
  check(await cancel(b)); check(await collect(at, [a, b, c]), 409)
  check(await cash(c)); const refused = await collect(at, [a, c]); check(refused, 409); assert.match(refused.msg, new RegExp('#' + c.data.numberId))
  assert.deepEqual([ledger([a, b, outside, pickup]), one(`SELECT paid FROM yshop_store_order WHERE id=${a.id}`)], [[], '0'])
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_table_payment WHERE table_id=${at.id}`), 0)
  const paid = check(await collect(at, [a], { method: 'bank_transfer', tendered: '50000' }))
  assert.deepEqual([paid.paymentMethod, paid.tendered, paid.change], ['bank_transfer', null, null])
  assert.deepEqual(ledger([a]), [[String(a.id), 'bank_transfer', '32000', '-', String(paid.id)]])
})

test('Thu chung cùng lúc thu lẻ một đơn: mỗi đơn đúng một bút toán, nhóm hoặc đủ hoặc không', async () => {
  for (let round = 0; round < 6; round++) {
    const at = table(); const orders = [await qr(at), await qr(at), await qr(at)]
    const wait = ms => new Promise(done => setTimeout(done, ms))
    const [group, single] = await Promise.all([wait((round % 3) * 4).then(() => collect(at, orders)), act(orders[2], 'transfer', { amount: orders[2].total })])
    assert.deepEqual([group.code, single.code].sort(), [0, 409])
    const rows = ledger(orders); assert.equal(rows.length, group.code === 0 ? 3 : 1)
    assert.ok(rows.every(row => row[1] === (group.code === 0 ? 'cash' : 'bank_transfer')))
  }
})

test('Thu chung gửi lặp trả kết quả cũ, hai người cùng thu chung chỉ một lần được ghi', async () => {
  const at = table(); const orders = [await qr(at), await qr(at)]; const requestId = uid()
  const results = await Promise.all(Array.from({ length: 5 }, () => collect(at, orders, { requestId, tendered: '70000' })))
  results.forEach(result => assert.deepEqual(check(result), results[0].data))
  assert.deepEqual(check(await collect(at, orders, { requestId, tendered: '70000' })), results[0].data)
  check(await collect(at, orders, { requestId, tendered: '80000' }), 409)
  assert.equal(ledger(orders).length, 2)
  const more = [await qr(at), await qr(at)]
  assert.deepEqual((await Promise.all(Array.from({ length: 4 }, () => collect(at, more)))).map(result => result.code).sort(), [0, 409, 409, 409])
  assert.equal(ledger(more).length, 2)
})

test('Chuyển bàn cùng lúc thu chung và pha chế không khóa chéo, tiền không mất', async () => {
  for (let round = 0; round < 5; round++) {
    const [from, to] = [table(), table()]; const orders = [await qr(from), await qr(from), await qr(from)]
    const [moved, paid, prepared] = await Promise.all([move(from, to, orders), collect(from, orders), act(orders[1], 'prepare', { preparationStatus: 'PREPARING' })])
    check(moved); check(prepared); if (paid.code !== 0) check(paid, 409)
    assert.equal(ledger(orders).length, paid.code === 0 ? 3 : 0)
    assert.deepEqual(await status(to), ['SERVING', 3, 3, paid.code === 0 ? 0 : 3, paid.code === 0 ? '0' : '96000'])
  }
})

test('Thu chung nằm đúng ca, số ca khớp sổ và hoàn từng đơn vẫn được', async () => {
  const shopId = branch(); const [from, to] = [table(), table()]; const [a, b, c] = [await qr(from), await qr(to), await counter(to)]
  relocate(shopId, [from, to], [a, b, c])
  const shift = check(await post('cash-shift/open', { shopId, openingCash: '100000' }))
  check(await move(from, to, [a], { merge: true })); check(await collect(to, [a, c], { tendered: '100000' })); check(await collect(to, [b], { method: 'bank_transfer' }))
  const current = async () => check(await get('cash-shift/current', { shopId })).shift
  let now = await current()
  assert.deepEqual([now.expectedCash, now.totals.net, now.totals.captureCount, now.totals.transfer.net], ['176000', '76000', 2, '32000'])
  assert.deepEqual(now.totals.sources.map(row => [row.source, row.cash.net, row.transfer.net]), [['QR', '32000', '32000'], ['COUNTER', '44000', '0']])
  check(await cancel(c, 'PAID', 'cash')); now = await current()
  assert.equal(now.expectedCash, '132000')
  assert.equal(num(`SELECT SUM(IF(event_type='CAPTURE',amount,-amount)) FROM yshop_store_guest_cash_ledger WHERE shift_id=${shift.id} AND method='cash'`), 32000)
  assert.deepEqual(sql(`SELECT SUM(l.amount)=p.amount,COUNT(*) FROM yshop_store_table_payment p JOIN yshop_store_guest_cash_ledger l ON l.table_payment_id=p.id
    WHERE p.shop_id=${shopId} AND l.event_type='CAPTURE' GROUP BY p.id ORDER BY p.id`), [['1', '2'], ['1', '1']])
  check(await post('cash-shift/close', { shopId, shiftId: shift.id, countedCash: '132000', expectedCash: '132000' }))
})

test('Khác chi nhánh và pha chế đều bị từ chối', async () => {
  const shopId = branch(); const [from, to, foreign] = [table(), table(), table()]; const [order, theirs] = [await qr(from), await qr(foreign)]
  const elsewhere = manager({ roleId: 91001, shop: shopId })
  for (const token of [barista, elsewhere]) {
    check(await move(from, to, [order], { token }), 403); check(await clear(from, [order], token), 403); check(await collect(from, [order], { token }), 403)
  }
  check(await get('desk-tables', { shopId: SHOP }, barista)); check(await get('desk-tables', { shopId: SHOP }, elsewhere), 403)
  check(await get('desk-tables/detail', { shopId: SHOP, tableId: from.id }, elsewhere), 403)
  // Không gửi chi nhánh thì máy chủ lấy chi nhánh được giao, bàn của nơi khác coi như không có.
  check(await admin('GET', `${base}desk-tables/detail?tableId=${from.id}`, { token: elsewhere }), 404)
  relocate(shopId, [foreign], [theirs])
  check(await move(from, foreign, [order]), 404); check(await move({ ...foreign, shopId: SHOP }, to, [theirs]), 404)
  assert.deepEqual([moveLog(order), moveLog(theirs), ledger([order])], [[], [], []])
})

test('Đơn cũ chưa phân loại vẫn giữ bàn, chuyển và thu chung được', async () => {
  const [from, to] = [table(), table()]; const [old, fresh] = [await qr(from), await qr(from)]
  sql(`UPDATE yshop_store_order SET order_source=NULL,service_mode=NULL WHERE id=${old.id}`)
  check(await move(from, to, [old, fresh])); check(await collect(to, [old, fresh]))
  assert.deepEqual([await status(from), await status(to), ledger([old, fresh]).length], [EMPTY, ['SERVING', 2, 2, 0, '0'], 2])
})

test('Đơn tồn từ ngày trước hiện riêng, không cộng vào tiền của khách đang ngồi', async () => {
  const at = table(); const old = await qr(at, { price: 60000 }); await serve(old)
  const lateNight = await qr(at, { price: 10000 }); const today = await qr(at)
  sql(`UPDATE yshop_store_order SET create_time=NOW()-INTERVAL 21 DAY, update_time=NOW()-INTERVAL 21 DAY WHERE id=${old.id};
    UPDATE yshop_store_order SET create_time=NOW()-INTERVAL 5 HOUR WHERE id=${lateNight.id}`)
  const view = await detail(at)
  assert.deepEqual([view.table.due, view.table.oldDue, view.oldOrderIds], ['42000', '60000', [old.id]], 'khách ngồi qua nửa đêm không phải đơn tồn')
  check(await collect(at, [lateNight, today])); assert.deepEqual([(await detail(at)).table.due, ledger([old])], ['0', []])
  await serve(lateNight); await serve(today); check(await clear(at, [old, lateNight, today]), 409)
  check(await collect(at, [old])); check(await clear(at, [old, lateNight, today])); assert.deepEqual(await status(at), EMPTY)
})

test('Đơn QR và đơn giao hàng cùng món, cùng lúc không khóa chéo nhau', async () => {
  const item = product({ price: 35000, stock: 500 }); const results = []
  for (let round = 0; round < 8; round++) results.push(...await Promise.all(Array.from({ length: 8 }, (_, i) => i % 2
    ? tableOrder({ items: [{ item, quantity: 1 }], at: table() })
    : app('POST', '/store/delivery/orders', { body: { shopId: SHOP, destinationId: 'vn-pilot-boundary', requestId: uid(), expectedTotal: '85000', items: [{ productId: item.id, sku: item.sku, quantity: 2 }] } }))))
  assert.deepEqual(results.filter(({ code }) => code !== 0).map(({ http, code, msg }) => [http, code, msg]), [])
})
