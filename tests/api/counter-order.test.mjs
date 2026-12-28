// Báo giá và tạo đơn do nhân viên nhập tại quầy (POS-07): gửi lại, tranh tồn kho, phân quyền và chi nhánh.
import test from 'node:test'
import assert from 'node:assert/strict'
import { SHOP, admin, app, staff, manager, member, memberToken, product, table, tableOrder, sql, one, num, uid, stockOf,
  plainProduct, legacyPlainProduct, PLACEHOLDER_TEXT } from './lib.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const CASHIER_ROLE = 91001
const UNAVAILABLE = 1009000102, STALE = 1009000101
/** Chi nhánh có trong YSHOP_COUNTER_ORDER_SHOP_IDS của backend test nhưng luôn đóng cửa. */
const CLOSED_SHOP = 99000001
const base = '/order/store-order/'
sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
  SELECT ${CLOSED_SHOP},'QA đóng cửa',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,0,'' FROM yshop_store_shop WHERE id=${SHOP}
  ON DUPLICATE KEY UPDATE status=0`)

const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const line = (item, quantity = 1, note) => ({ productId: item.id, sku: item.sku, quantity, ...(note ? { note } : {}) })
const quote = (body, token = cashier) => admin('POST', base + 'counter-quote', { token, body: { shopId: SHOP, serviceMode: 'PICKUP', ...body } })
const create = (body, token = cashier) => admin('POST', base + 'counter-create', { token, body: { shopId: SHOP, serviceMode: 'PICKUP', requestId: uid(), ...body } })
const act = (order, action, body, token = owner) => admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: SHOP, ...body } })
const stock = (item, n) => assert.deepEqual(stockOf(item), { product: n, sku: n })
const ordersOf = item => num(`SELECT COUNT(DISTINCT oid) FROM yshop_store_order_cart_info WHERE product_id=${item.id}`)

test('Đơn mang đi: báo giá, tạo đơn, lưu đủ nguồn, người tạo và trừ tồn một lần', async () => {
  const item = product({ price: 44000 }); const items = [line(item, 2, 'Ít đá')]
  const priced = check(await quote({ items }))
  assert.deepEqual([priced.total, priced.currency, priced.serviceMode, priced.tableId, priced.tableLabel], ['88000', 'VND', 'PICKUP', null, 'Mang đi'])
  assert.deepEqual([priced.items[0].name, priced.items[0].unitPrice, priced.items[0].lineTotal, priced.items[0].note], [item.title, '44000', '88000', 'Ít đá'])
  stock(item, 50)

  const order = check(await create({ items, expectedTotal: priced.total }))
  const { id, orderId, numberId, createTime, ...rest } = order
  assert.deepEqual(rest, { shopId: SHOP, serviceMode: 'PICKUP', tableId: null, tableLabel: 'Mang đi', currency: 'VND', total: '88000', preparationStatus: 'PENDING', paymentStatus: 'UNPAID' })
  assert.match(orderId, /^[0-9a-f]{32}$/); assert.ok(id > 0 && numberId > 0 && createTime)
  assert.deepEqual(sql(`SELECT order_source,service_mode,order_type,uid,guest_table_id,guest_request_key,paid,total_num,number_id,
      counter_actor_id=(SELECT id FROM system_users WHERE username='vncashier') FROM yshop_store_order WHERE id=${id}`)[0],
    ['COUNTER', 'PICKUP', 'takein', '0', 'NULL', 'NULL', '0', '2', String(numberId), '1'])
  assert.equal(one(`SELECT change_message FROM yshop_store_order_status WHERE oid=${id}`), 'Nhân viên đã tạo đơn tại quầy')
  stock(item, 48)
})

test('Đơn tại bàn: gắn đúng bàn và hiện ở hàng chờ của bàn đó cùng đơn QR', async () => {
  const at = table(); const item = product()
  const order = check(await create({ serviceMode: 'DINE_IN', tableId: at.id, items: [line(item)], expectedTotal: '30000' }))
  assert.deepEqual([order.tableId, order.tableLabel, order.serviceMode], [at.id, at.label, 'DINE_IN'])
  const guest = await tableOrder({ items: [{ item }], at }); check(guest)
  const queue = check(await admin('GET', `${base}guest-queue?shopId=${SHOP}&tableId=${at.id}&pageNo=1&pageSize=10`, { token: barista })).list
  assert.deepEqual(queue.map(row => [row.id, row.orderSource]), [[order.id, 'COUNTER'], [guest.id, 'QR']])
})

test('Đơn quầy đi hết luồng pha, tem và thu tiền', async () => {
  const item = product(); const order = check(await create({ items: [line(item, 2)], expectedTotal: '60000' }))
  check(await act(order, 'prepare', { preparationStatus: 'PREPARING' }, barista))
  assert.deepEqual(sql(`SELECT table_label,cup_number,total_cups FROM yshop_store_guest_label_job WHERE order_id=${order.id} ORDER BY cup_number`), [['Mang đi', '1', '2'], ['Mang đi', '2', '2']])
  check(await act(order, 'cash', { amount: '60000' }, cashier))
})

const at = table(); const disabled = table(); const foreign = table(SHOP + 1)
sql(`UPDATE yshop_store_table SET enabled=0 WHERE id=${disabled.id}`)
for (const [name, body, code] of [
  ['thiếu bàn khi ngồi tại bàn', { serviceMode: 'DINE_IN' }, 400],
  ['mang đi mà chọn bàn', { tableId: at.id }, 400],
  ['bàn đã khóa', { serviceMode: 'DINE_IN', tableId: disabled.id }, 404],
  ['bàn của chi nhánh khác', { serviceMode: 'DINE_IN', tableId: foreign.id }, 404],
  ['cách phục vụ lạ', { serviceMode: 'DELIVERY' }, 400], ['thiếu cách phục vụ', { serviceMode: null }, 400],
  ['giỏ trống', { items: [] }, 400], ['51 dòng', { size: 51 }, 400], ['số lượng 0', { quantity: 0 }, 400],
  ['ghi chú xuống dòng', { note: 'ít\nđá' }, 400], ['món ẩn', { options: { show: 0 } }, UNAVAILABLE],
  ['món chi nhánh khác', { options: { shop: SHOP + 1 } }, UNAVAILABLE], ['không đủ tồn', { options: { stock: 0 } }, UNAVAILABLE],
]) test('Từ chối ở cả báo giá và tạo đơn: ' + name, async () => {
  const { options, size = 1, quantity = 1, note, ...fields } = body
  const item = product(options); const before = stockOf(item)
  const items = Array.from({ length: size }, () => line(item, quantity, note))
  check(await quote({ items, ...fields }), code)
  check(await create({ items, expectedTotal: '30000', ...fields }), code)
  assert.equal(ordersOf(item), 0); assert.deepEqual(stockOf(item), before)
})

for (const requestId of [undefined, 'ngan', 'a'.repeat(65), 'có dấu cách không hợp lệ 123']) test('Từ chối mã yêu cầu ' + requestId, async () => {
  check(await create({ items: [line(product())], expectedTotal: '30000', requestId: requestId ?? null }), 400)
})

test('Gửi lại cùng mã trả đơn cũ dù đã đổi giá, khóa bàn, ẩn món hoặc đã thu tiền', async () => {
  const place = table(); const item = product()
  const body = { serviceMode: 'DINE_IN', tableId: place.id, items: [line(item)], expectedTotal: '30000', requestId: uid() }
  const order = check(await create(body))
  sql(`UPDATE yshop_store_product SET price=99000,is_show=0 WHERE id=${item.id}; UPDATE yshop_store_product_attr_value SET price=99000 WHERE product_id=${item.id};
    UPDATE yshop_store_table SET enabled=0 WHERE id=${place.id}`)
  assert.deepEqual(check(await create(body)), order)
  assert.deepEqual(check(await create(body, owner)), order, 'nhân viên khác gửi lại')
  check(await act(order, 'cash', { amount: '30000' }))
  assert.deepEqual(check(await create(body)), { ...order, paymentStatus: 'PAID' })
  assert.equal(ordersOf(item), 1); stock(item, 49)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_order_status WHERE oid=${order.id}`), 1)
})

test('Cùng mã nhưng đổi nội dung thì báo xung đột và không tạo thêm đơn', async () => {
  const [first, second] = [table(), table()]; const item = product(); const other = product()
  const body = { serviceMode: 'DINE_IN', tableId: first.id, items: [line(item)], expectedTotal: '30000', requestId: uid() }
  check(await create(body))
  for (const change of [{ items: [line(other)] }, { items: [line(item, 2)], expectedTotal: '60000' }, { items: [line(item, 1, 'Ít đá')] },
    { tableId: second.id }, { serviceMode: 'PICKUP', tableId: null }, { expectedTotal: '29000' }]) {
    check(await create({ ...body, ...change }), 409)
  }
  assert.equal(ordersOf(item), 1); assert.equal(ordersOf(other), 0); stock(item, 49)
})

test('Yêu cầu mới với giá cũ phải báo giá lại, sau đó dùng tiếp mã đó được', async () => {
  const item = product(); const body = { items: [line(item)], requestId: uid() }
  sql(`UPDATE yshop_store_product_attr_value SET price=35000 WHERE product_id=${item.id}`)
  check(await create({ ...body, expectedTotal: '30000' }), STALE)
  assert.equal(ordersOf(item), 0); stock(item, 50)
  const { total } = check(await quote({ items: body.items }))
  assert.equal(check(await create({ ...body, expectedTotal: total })).total, '35000')
})

for (const serviceMode of ['PICKUP', 'DINE_IN']) test(`Mười lần gửi đồng thời chỉ sinh một đơn (${serviceMode})`, async () => {
  const item = product({ stock: 1 })
  const body = { serviceMode, tableId: serviceMode === 'DINE_IN' ? table().id : null, items: [line(item)], expectedTotal: '30000', requestId: uid() }
  const results = await Promise.all(Array.from({ length: 10 }, (_, i) => create(body, i % 2 ? owner : cashier)))
  const orders = results.map(result => check(result))
  assert.equal(new Set(orders.map(order => order.id)).size, 1)
  assert.equal(ordersOf(item), 1); stock(item, 0)
})

test('Thu ngân và khách quét QR tranh ly cuối, chỉ một người mua được', async () => {
  const item = product({ stock: 1 }); const tables = [table(), table(), table()]
  const results = await Promise.all([
    ...Array.from({ length: 4 }, () => create({ items: [line(item)], expectedTotal: '30000' })),
    ...tables.map(place => tableOrder({ items: [{ item }], at: place })),
  ])
  assert.deepEqual(results.map(result => result.code).sort((a, b) => a - b), [0, ...Array(6).fill(UNAVAILABLE)])
  assert.equal(ordersOf(item), 1); stock(item, 0)
})

test('Đơn quầy và đơn QR gọi chung hai món theo thứ tự ngược nhau không làm nhau lỗi', async () => {
  const [a, b] = [product(), product()]; const seats = Array.from({ length: 8 }, () => table())
  const results = await Promise.all(seats.flatMap((place, i) => [
    create({ serviceMode: i % 2 ? 'DINE_IN' : 'PICKUP', tableId: i % 2 ? place.id : null, items: [line(b), line(a)], expectedTotal: '60000' }),
    tableOrder({ items: [{ item: a }, { item: b }], at: place }),
  ]))
  results.forEach(result => check(result))
  stock(a, 34); stock(b, 34)
})

test('Hai ly cùng tùy chọn khác ghi chú được tách dòng, tính chung tồn kho và hoàn đủ khi hủy', async () => {
  const item = product({ stock: 3 }); const items = [line(item, 1, 'Ít đá'), line(item, 1, 'Không đường')]
  check(await quote({ items: [line(item, 1, 'Ít đá'), line(item, 1, 'Ít đá')] }), 400)
  const short = await quote({ items: [line(item, 2, 'Ít đá'), line(item, 2)] })
  check(short, UNAVAILABLE); assert.match(short.msg, /Hiện còn 3/)
  const order = check(await create({ items, expectedTotal: '60000' }))
  assert.deepEqual(sql(`SELECT JSON_UNQUOTE(JSON_EXTRACT(cart_info,'$.note')) FROM yshop_store_order_cart_info WHERE oid=${order.id} ORDER BY id`), [['Ít đá'], ['Không đường']])
  stock(item, 1)
  check(await act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus: 'UNPAID', expectedPreparationStatus: 'PENDING' }))
  stock(item, 3)
})

test('Pha chế, thu ngân chi nhánh khác, khách và người chưa đăng nhập bị từ chối', async () => {
  const item = product(); const body = { items: [line(item)], expectedTotal: '30000' }
  for (const [name, token, code] of [['pha chế', barista, 403], ['thu ngân chi nhánh khác', manager({ roleId: CASHIER_ROLE, shop: SHOP + 1 }), 403],
    ['khách thành viên', memberToken(member()), 401], ['chưa đăng nhập', undefined, 401]]) {
    for (const call of [quote, create]) {
      const options = token ? [body, token] : [body, null]
      const result = await call(...options)
      assert.ok(result.code === code || (code === 401 && result.code === 403), `${name}: ${result.code} ${result.msg}`)
    }
  }
  assert.equal(ordersOf(item), 0); stock(item, 50)
  check(await create({ ...body, shopId: null }), 0)
  check(await create({ ...body, shopId: null }, owner), 400)
})

test('Thực đơn quầy có đủ nhóm, tùy chọn, giá và tồn, bỏ món ẩn và món chi nhánh khác', async () => {
  const drink = product({ name: 'Trà quầy ' + uid().slice(0, 6), skus: [{ sku: '50%,M', price: 30000, stock: 5 }, { sku: '50%,L', price: 35000, stock: 0 }] })
  sql(`INSERT INTO yshop_store_product_attr (product_id,attr_name,attr_values) VALUES (${drink.id},'Size','M,L'),(${drink.id},'Đường','50%')`)
  const plain = await plainProduct({ price: 25000, stock: 9 }); const legacy = legacyPlainProduct({ price: 21000, stock: 4 })
  const hidden = product({ show: 0 }); const foreign = product({ shop: SHOP + 1 }); const odd = product({ price: 1000.5 })
  const menu = check(await admin('GET', `${base}counter-menu?shopId=${SHOP}`, { token: cashier }))
  const items = new Map(menu.categories.flatMap(category => category.items).map(item => [item.id, item]))
  assert.deepEqual(items.get(drink.id).groups, [{ name: 'Size', values: ['M', 'L'] }, { name: 'Đường', values: ['50%'] }])
  assert.deepEqual(items.get(drink.id).variants, [{ sku: '50%,M', price: '30000', stock: 5 }, { sku: '50%,L', price: '35000', stock: 0 }])
  assert.deepEqual([items.get(plain.id).groups, items.get(plain.id).variants], [[], [{ sku: '', price: '25000', stock: 9 }]])
  assert.deepEqual([items.get(legacy.id).groups, items.get(legacy.id).variants], [[], [{ sku: '', price: '21000', stock: 4 }]])
  for (const item of [hidden, foreign, odd]) assert.equal(items.has(item.id), false)
  assert.doesNotMatch(JSON.stringify([items.get(plain.id), items.get(legacy.id)]), PLACEHOLDER_TEXT)
  for (const item of [plain, legacy]) check(await create({ items: [line(item)], expectedTotal: items.get(item.id).variants[0].price }))
})

test('Chi nhánh bán tại quầy và thực đơn theo đúng quyền', async () => {
  const shops = async token => admin('GET', base + 'counter-shops', { token })
  assert.deepEqual(check(await shops(cashier)).map(shop => shop.id), [SHOP])
  assert.deepEqual(check(await shops(manager({ roleId: CASHIER_ROLE, shop: product().id }))), [])
  check(await shops(barista), 403)
  check(await admin('GET', `${base}counter-menu?shopId=${SHOP}`, { token: barista }), 403)
  check(await admin('GET', `${base}counter-menu?shopId=${SHOP + 1}`, { token: cashier }), 403)
  check(await admin('GET', `${base}counter-menu?shopId=${CLOSED_SHOP}`, { token: owner }), 1009000105)
})

test('Chỉ nhận đơn ở chi nhánh đã bật bán tại quầy và đang mở cửa', async () => {
  const items = [line(product())]
  const off = await quote({ shopId: SHOP + 1, items }, owner); check(off, 403); assert.match(off.msg, /chưa bật bán tại quầy/)
  const closed = await create({ shopId: CLOSED_SHOP, items, expectedTotal: '30000' }, owner)
  check(closed, 1009000105); assert.match(closed.msg, /tạm ngừng nhận đơn/)
})
