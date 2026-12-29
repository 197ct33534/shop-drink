// Xuất Excel đơn gọi bằng QR: đúng bộ lọc của danh sách, đúng cột, đúng quyền và chi nhánh.
import test, { after } from 'node:test'
import assert from 'node:assert/strict'
import { BASE, SHOP, admin, app, staff, product, table, tableOrder, manager, sql, one, num, uid, vietQrWebhook, xlsxFiles, xlsxRows } from './lib.mjs'

const base = '/order/store-order/'
const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const check = (result, code = 0) => { assert.equal(result.code, code, `${result.msg} (cần ${code})`); return result.data }

/** Tải tệp. Trả về buffer khi là xlsx, ngược lại là thân JSON báo lỗi. */
async function download(kind, query = {}, token = owner) {
  const response = await fetch(`${BASE}/admin-api${base}${kind}/export-excel?${new URLSearchParams(query)}`,
    { headers: token ? { Authorization: 'Bearer ' + token } : {}, signal: AbortSignal.timeout(20_000) })
  const buffer = Buffer.from(await response.arrayBuffer())
  return buffer.toString('latin1', 0, 2) === 'PK' ? { code: 0, buffer, headers: response.headers }
    : { ...JSON.parse(buffer.toString('utf8') || '{}'), http: response.status }
}
const rows = async (kind, query, token) => { const file = await download(kind, query, token); check(file); return xlsxRows(file.buffer) }
const ids = list => list.map(row => row['Mã đơn'])

/** Chỉ chi nhánh mẫu bật VND mới nhận đơn, nên đặt ở đó rồi chuyển sang chi nhánh riêng của test. */
function branch() {
  const id = product().id
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${id},'QA ${id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,'' FROM yshop_store_shop WHERE id=${SHOP}`)
  return id
}
const move = (order, shop) => sql(`UPDATE yshop_store_order SET shop_id=${shop} WHERE id=${order.id};
  UPDATE yshop_store_table SET shop_id=${shop} WHERE id=${order.at?.id ?? 0}`)
async function desk(shop, options = {}) {
  const order = await tableOrder({ items: [{ item: product() }], ...options }); check(order)
  if (shop) move(order, shop)
  return order
}
async function delivery(shop) {
  const item = product({ price: 35000 })
  const body = { shopId: SHOP, destinationId: 'vn-pilot-boundary', requestId: uid(), expectedTotal: '50000', items: [{ productId: item.id, sku: item.sku, quantity: 1 }] }
  const { orderId } = check(await app('POST', '/store/delivery/orders', { body }))
  const order = { orderId, item, requestId: body.requestId, total: '50000', id: num(`SELECT id FROM yshop_store_order WHERE order_id='${orderId}'`) }
  if (shop) move(order, shop)
  return order
}
const act = async (order, action, body, token, shop = SHOP) => check(await admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: shop, ...body } }))

/** Vai trò mới có quyền xem và xuất đơn, như khi chủ quán tick quyền cho quản lý chi nhánh. */
const roles = []
async function exporter(shop) {
  const roleId = check(await admin('POST', '/system/role/create', { token: owner, body: { name: 'Xuất ' + uid().slice(0, 8), code: 'qa_' + uid(), sort: 99 } }))
  roles.push(roleId)
  const menuIds = sql("SELECT id FROM system_menu WHERE deleted=0 AND permission IN ('order:store-order:query','order:store-order:export')").map(([id]) => Number(id))
  check(await admin('POST', '/system/permission/assign-role-menu', { token: owner, body: { roleId, menuIds } }))
  return manager({ roleId, shop })
}
after(async () => { for (const id of roles) await admin('DELETE', '/system/role/delete?id=' + id, { token: owner }) })

/** Số ngày kiểu Excel của một giờ ghi trên đồng hồ. */
const serial = text => Date.parse(text.replace(' ', 'T') + 'Z') / 86_400_000 + 25_569
const sameTime = (actual, text) => assert.ok(Math.abs(actual - serial(text)) < 1 / 86_400, `${actual} phải là ${text}`)

test('Đơn tại bàn: tệp có đủ bàn, món, số tiền, phương thức, trạng thái và giờ Việt Nam', async () => {
  const shop = branch()
  const tea = product({ skus: [{ sku: '50%,Ít đá,M', price: 40000, stock: 5 }], name: 'Trà sữa <Hồng Trà> & bạn' }); const coffee = product({ price: 25000 })
  sql(`INSERT INTO yshop_store_product_attr (product_id,attr_name,attr_values) VALUES (${tea.id},'Đường','100%,50%'),(${tea.id},'Đá','Ít đá'),(${tea.id},'Size','M')`)
  const order = await desk(null, { items: [{ item: tea, quantity: 2, note: 'Cho thêm ống hút' }, { item: coffee }] })
  await act(order, 'transfer', { amount: order.total }, cashier)
  move(order, shop)
  // Đơn sát nửa đêm phải giữ đúng ngày theo giờ Việt Nam.
  sql(`UPDATE yshop_store_order SET create_time='2026-01-01 00:00:05', pay_time='2026-01-01 00:07:00' WHERE id=${order.id}`)
  const file = await download('guest-history', { shopId: shop }); check(file)
  const [row, ...rest] = xlsxRows(file.buffer)
  assert.equal(rest.length, 0)
  sameTime(row['Giờ đặt đơn'], '2026-01-01 00:00:05'); sameTime(row['Giờ thu tiền'], '2026-01-01 00:07:00')
  delete row['Giờ đặt đơn']; delete row['Giờ thu tiền']
  assert.deepEqual(row, {
    'Mã đơn': order.orderId, 'Số nhận món': one(`SELECT number_id FROM yshop_store_order WHERE id=${order.id}`), 'Chi nhánh': 'QA ' + shop, 'Bàn': order.at.label,
    'Món đã gọi': `2 × ${tea.title} (50% đường · Ít đá · M). Ghi chú: Cho thêm ống hút\n1 × ${coffee.title} (M)`, 'Số ly': 3,
    'Số tiền phải trả (₫)': 105000, 'Đã hoàn (₫)': '', 'Trạng thái thanh toán': 'Đã thanh toán', 'Phương thức thanh toán': 'Chuyển khoản', 'Pha chế': 'Chờ pha chế',
  })
  const { styles } = xlsxFiles(file.buffer)
  assert.match(styles, /formatCode="dd\/MM\/yyyy HH:mm"/i); assert.match(styles, /wrapText="(1|true)"/)
  assert.match(decodeURIComponent(file.headers.get('content-disposition')), /don-qr-tai-ban\.xlsx/)
})

test('Giờ đặt đơn trong tệp là giờ Việt Nam hiện tại', async () => {
  const shop = branch(); await desk(shop)
  const [row] = await rows('guest-history', { shopId: shop })
  const now = serial(new Date().toLocaleString('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }))
  assert.ok(Math.abs(row['Giờ đặt đơn'] - now) < 5 / 1440, `${row['Giờ đặt đơn']} so với ${now}`)
})

test('Trạng thái thanh toán và phương thức ghi đúng cho từng loại đơn', async () => {
  const shop = branch()
  const [unpaid, cash, refunded, review] = await Promise.all([1, 2, 3, 4].map(() => desk()))
  const cancel = (order, refundMethod) => act(order, 'cancel', { refundMethod, reason: 'Khách đổi ý', expectedPaymentStatus: 'PAID', expectedPreparationStatus: 'PENDING' }, cashier)
  await act(cash, 'cash', { amount: cash.total }, cashier)
  await act(refunded, 'cash', { amount: refunded.total }, cashier); await cancel(refunded, 'cash')
  check(await app('POST', '/store/table/orders/vietqr', { body: { orderId: review.orderId, requestId: review.requestId } }))
  check(await vietQrWebhook({ orderCode: String(review.id), linkId: 'SIM-' + review.id, reference: uid(), receiver: 'SIM-SHOP-' + SHOP, amount: review.total, currency: 'VND' }))
  await cancel(review)
  for (const order of [unpaid, cash, refunded, review]) move(order, shop)
  const list = await rows('guest-history', { shopId: shop })
  const state = order => { const row = list.find(item => item['Mã đơn'] === order.orderId); return [row['Trạng thái thanh toán'], row['Phương thức thanh toán'], row['Pha chế'], row['Giờ thu tiền'] !== ''] }
  assert.deepEqual(state(unpaid), ['Chưa thanh toán', '', 'Chờ pha chế', false])
  assert.deepEqual(state(cash), ['Đã thanh toán', 'Tiền mặt', 'Chờ pha chế', true])
  assert.deepEqual(state(refunded), ['Đã hoàn tiền', 'Tiền mặt', 'Đã hủy', true])
  assert.deepEqual(state(review), ['Chờ đối soát hoàn tiền', 'VietQR (mô phỏng)', 'Đã hủy', true])
})

test('Lọc theo bàn: tệp khớp danh sách, lấy cả các trang sau, bỏ đơn đã xóa và đơn không gọi bằng QR', async () => {
  const shop = branch(); const at = table(); const orders = []
  for (let i = 0; i < 12; i++) orders.push(await desk(null, { at }))
  const other = await desk(shop); const removed = await desk(shop); const counter = await desk(shop)
  for (const order of orders) move(order, shop)
  sql(`UPDATE yshop_store_order SET is_system_del=1 WHERE id=${removed.id}; UPDATE yshop_store_order SET guest_table_id=NULL WHERE id=${counter.id}`)
  for (const [filter, expected] of [[{ tableId: at.id }, orders], [{}, [...orders, other]]]) {
    const query = { shopId: shop, ...filter }
    const page = check(await admin('GET', `${base}guest-history?${new URLSearchParams({ ...query, pageNo: 1, pageSize: 10 })}`, { token: owner }))
    const exported = ids(await rows('guest-history', query))
    assert.equal(page.total, expected.length)
    assert.deepEqual(exported, expected.toSorted((a, b) => b.id - a.id).map(order => order.orderId))
    assert.deepEqual(exported.slice(0, 10), page.list.map(order => order.orderId), 'cùng thứ tự với danh sách')
  }
  assert.deepEqual(await rows('guest-history', { shopId: shop, tableId: table().id }), [], 'bàn chưa có đơn cho tệp chỉ có tiêu đề')
})

test('Đơn giao hàng: có địa chỉ, phí giao, món và không lẫn với đơn tại bàn', async () => {
  const shop = branch(); const atTable = await desk(shop); const order = await delivery()
  await act(order, 'delivery-cash', { amount: '50000' }, cashier); move(order, shop)
  const pending = await delivery(shop)
  const file = await download('guest-delivery-history', { shopId: shop }); check(file)
  const list = xlsxRows(file.buffer)
  assert.deepEqual(ids(list), [pending.orderId, order.orderId])
  assert.deepEqual(ids(await rows('guest-history', { shopId: shop })), [atTable.orderId])
  const [waiting, row] = list
  assert.deepEqual([waiting['Trạng thái thanh toán'], waiting['Phương thức thanh toán'], waiting['Giờ thu tiền']], ['Chưa thanh toán', 'Tiền mặt', ''])
  sameTime(row['Giờ đặt đơn'], one(`SELECT create_time FROM yshop_store_order WHERE id=${order.id}`))
  sameTime(row['Giờ thu tiền'], one(`SELECT pay_time FROM yshop_store_order WHERE id=${order.id}`))
  delete row['Giờ đặt đơn']; delete row['Giờ thu tiền']
  assert.deepEqual(row, {
    'Mã đơn': order.orderId, 'Số nhận món': one(`SELECT number_id FROM yshop_store_order WHERE id=${order.id}`), 'Chi nhánh': 'QA ' + shop,
    'Địa chỉ giao': one(`SELECT user_address FROM yshop_store_order WHERE id=${order.id}`), 'Khoảng cách (km)': 3,
    'Món đã gọi': `1 × ${order.item.title} (M)`, 'Số ly': 1, 'Phí giao (₫)': 15000, 'Số tiền phải trả (₫)': 50000,
    'Trạng thái thanh toán': 'Đã thanh toán', 'Phương thức thanh toán': 'Tiền mặt', 'Pha chế': 'Chờ pha chế',
  })
  assert.match(decodeURIComponent(file.headers.get('content-disposition')), /don-qr-giao-hang\.xlsx/)
})

for (const kind of ['guest-history', 'guest-delivery-history']) {
  test(`${kind}: thu ngân, pha chế, quản lý chưa có quyền xuất và khách chưa đăng nhập bị chặn`, async () => {
    for (const token of [cashier, barista, manager()]) {
      check(await admin('GET', `${base}${kind}?shopId=${SHOP}&pageNo=1&pageSize=1`, { token }))
      check(await download(kind, { shopId: SHOP }, token), 403)
    }
    check(await download(kind, { shopId: SHOP }, null), 401)
  })

  test(`${kind}: người có quyền xuất chỉ lấy được đơn của chi nhánh mình`, async () => {
    const [mine, other] = [branch(), branch()]; const make = kind === 'guest-history' ? desk : delivery
    const own = await make(mine); const foreign = await make(other)
    const token = await exporter(mine)
    assert.deepEqual(ids(await rows(kind, { shopId: mine }, token)), [own.orderId])
    assert.deepEqual(ids(await rows(kind, {}, token)), [own.orderId], 'không gửi chi nhánh thì lấy chi nhánh được giao')
    check(await download(kind, { shopId: other }, token), 403)
    if (foreign.at) assert.deepEqual(await rows(kind, { tableId: foreign.at.id }, token), [], 'bàn của chi nhánh khác không ra đơn')
    assert.deepEqual(ids(await rows(kind, { shopId: other })), [foreign.orderId], 'chủ quán xuất được chi nhánh khác')
  })

  test(`${kind}: chủ quán phải chọn chi nhánh, bộ lọc sai bị từ chối`, async () => {
    check(await download(kind), 400)
    check(await download(kind, { shopId: -1 }), 400)
  })
}
