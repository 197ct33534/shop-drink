// Giờ bán, ngày nghỉ và tạm ngừng nhận đơn của khách (GIO-01).
// Chi nhánh mẫu 91001 dùng chung với các tệp chạy song song nên không bao giờ bị đóng cửa ở đây.
import test, { beforeEach } from 'node:test'
import assert from 'node:assert/strict'
import { SHOP, admin, app, staff, manager, product, table, tableOrder, sql, one, num, uid, stockOf } from './lib.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const CASHIER_ROLE = 91001
const CLOSED = 1009000110
/** Chi nhánh riêng của tệp này. Có trong VND_PILOT_SHOP_IDS và YSHOP_COUNTER_ORDER_SHOP_IDS của backend test. */
const HOURS_SHOP = 99000071
sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,distance,min_price,delivery_price,notice,status,admin_id)
  SELECT ${HOURS_SHOP},'QA giờ bán',mobile,images,address,address_map,start_time,end_time,lng,lat,distance,min_price,delivery_price,notice,1,'' FROM yshop_store_shop WHERE id=${SHOP}
  ON DUPLICATE KEY UPDATE status=1`)
const reset = () => sql(['yshop_store_hours', 'yshop_store_hours_special', 'yshop_store_hours_window', 'yshop_store_order_pause']
  .map(name => `DELETE FROM ${name} WHERE shop_id=${HOURS_SHOP};`).join('') + `UPDATE yshop_store_shop SET status=1 WHERE id=${HOURS_SHOP}`)
beforeEach(reset)

const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const MINUTE = 60_000, DAY = 24 * 60 * MINUTE
/** Ngày, thứ và giờ tại Việt Nam, không phụ thuộc múi giờ của máy chạy test. */
function vn(epoch = Date.now()) {
  const text = new Date(epoch + 7 * 60 * MINUTE).toISOString()
  return { day: text.slice(0, 10), time: text.slice(11, 16), weekday: new Date(epoch + 7 * 60 * MINUTE).getUTCDay() || 7 }
}
const at = text => Date.parse(text + ':00+07:00')
const window = text => { const [opensAt, closesAt] = text.split('-'); return { opensAt, closesAt } }
const weekly = (weekday, ...windows) => ({ weekday, windows: windows.map(window) })
const everyDay = (...windows) => [1, 2, 3, 4, 5, 6, 7].map(weekday => weekly(weekday, ...windows))
const special = (day, note, ...windows) => ({ day, note, windows: windows.map(window) })
const draft = (hours = {}) => ({ weeklyEnabled: !!hours.weekly, weekly: [], specialDays: [], ...hours })
const config = (token = owner, shopId = HOURS_SHOP) => admin('GET', `/store/hours/config?shopId=${shopId}`, { token })
async function save(hours, { token = owner, shopId = HOURS_SHOP, version } = {}) {
  return admin('PUT', '/store/hours/config', { token, body: { shopId, version: version ?? check(await config()).version, hours: draft(hours) } })
}
const preview = (hours, time, token = owner) => admin('POST', '/store/hours/preview', { token, body: { shopId: HOURS_SHOP, hours: draft(hours), at: time && at(time) } })
const desk = (token = owner, shopId = HOURS_SHOP) => admin('GET', `/store/hours/desk?shopId=${shopId}`, { token })
const pause = (body = {}, token = owner) => admin('PUT', '/store/hours/pause', { token, body: { shopId: HOURS_SHOP, reason: 'Quán đang đông', ...body } })
const resume = (token = owner, shopId = HOURS_SHOP) => admin('PUT', '/store/hours/resume', { token, body: { shopId } })
/** Một giờ trong ngày hôm nay, chắc chắn không phải lúc này. */
const elsewhereToday = () => vn().time < '12:00' ? '22:00-23:00' : '01:00-02:00'
const closeByHours = async () => check(await save({ weekly: everyDay(elsewhereToday()) }))

const drink = () => product({ shop: HOURS_SHOP })
const order = (item = drink(), options = {}) => tableOrder({ items: [{ item }], at: table(HOURS_SHOP), ...options })
const again = placed => app('POST', '/store/table/orders', { body: placed.body })
const ordersOf = item => num(`SELECT COUNT(DISTINCT oid) FROM yshop_store_order_cart_info WHERE product_id=${item.id}`)
const line = item => ({ productId: item.id, sku: item.sku, quantity: 1 })
const shop = async (id = HOURS_SHOP) => check(await app('GET', '/store/getShop?shop_id=' + id))
const delivery = (item, body = {}) => app('POST', '/store/delivery/orders', { body: { shopId: HOURS_SHOP, destinationId: 'vn-pilot-boundary',
  requestId: uid(), expectedTotal: '50000', items: [line(item)], ...body } })
const counter = (item, body = {}, token = owner) => admin('POST', '/order/store-order/counter-create', { token, body: { shopId: HOURS_SHOP,
  serviceMode: 'PICKUP', items: [line(item)], requestId: uid(), expectedTotal: String(item.price), ...body } })
const act = (placed, action, body) => admin('PUT', '/order/store-order/guest-' + action, { token: owner, body: { id: placed.id, shopId: HOURS_SHOP, ...body } })

/** Đơn của khách bị từ chối với đúng lý do, không tạo đơn và không trừ tồn. Thực đơn và giá vẫn xem được. */
async function refused(state, message) {
  const item = drink(); const place = table(HOURS_SHOP)
  for (const result of [await order(item, { at: place }), await delivery(item)]) { check(result, CLOSED); assert.match(result.msg, message) }
  assert.equal(ordersOf(item), 0); assert.deepEqual(stockOf(item), { product: 50, sku: 50 })
  check(await app('GET', '/store/table/resolve?token=' + place.token))
  check(await app('GET', '/product/products?shopId=' + HOURS_SHOP)); check(await app('GET', '/product/detail/' + item.id))
  const quote = check(await app('POST', '/store/table/quote', { body: { token: place.token, items: [line(item)] } }))
  assert.equal(quote.total, '30000')
  for (const { ordering } of [quote, await shop()]) { assert.equal(ordering.state, state); assert.match(ordering.message, message) }
  return quote.ordering
}
async function accepted() {
  const item = drink(); const place = table(HOURS_SHOP)
  const quote = check(await app('POST', '/store/table/quote', { body: { token: place.token, items: [line(item)] } }))
  assert.deepEqual(quote.ordering, { state: 'OPEN' }); assert.deepEqual((await shop()).ordering, { state: 'OPEN' })
  const placed = await order(item, { at: place }); check(placed)
  // Tuyến giao hàng mô phỏng chỉ có ở chi nhánh mẫu, nên ở đây đơn giao hàng qua được bước xét giờ rồi dừng ở tính tuyến.
  check(await delivery(item), 503)
  return { ...placed, item }
}

test('Chưa cấu hình thì nhận đơn suốt ngày như trước, kể cả chi nhánh mẫu', async () => {
  const { version, hours, current, updatedBy } = check(await config())
  assert.deepEqual({ version, hours, current, updatedBy }, { version: 0, hours: { weeklyEnabled: false, weekly: [], specialDays: [] }, current: { state: 'OPEN' }, updatedBy: null })
  await accepted()
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_hours WHERE shop_id=${HOURS_SHOP}`), 0, 'xem cấu hình không ghi gì')
  assert.deepEqual((await shop(SHOP)).ordering, { state: 'OPEN' })
  const item = product({ price: 35000 })
  const quote = check(await app('POST', '/store/delivery/orders/quote', { body: { shopId: SHOP, destinationId: 'vn-pilot-boundary', items: [line(item)] } }))
  assert.deepEqual(quote.ordering, { state: 'OPEN' })
})

test('Ngoài giờ: từ chối đơn QR và giao hàng, nói giờ mở lại, vẫn xem được món và giá', async () => {
  await closeByHours()
  const { reopensAt } = await refused('OUTSIDE_HOURS', /^Quán đang ngoài giờ nhận đơn\. Nhận đơn lại lúc \d\d:00 (hôm nay|ngày mai)\.$/)
  assert.ok(reopensAt > Date.now() && reopensAt < Date.now() + DAY)
  assert.equal(vn(reopensAt).time, elsewhereToday().slice(0, 5))
  check(await save({ weekly: everyDay('00:00-00:00') }))
  await accepted()
})

test('Ca qua nửa đêm thuộc về ngày mở: đơn sau nửa đêm vẫn nhận, hết khung thì thôi', async () => {
  const yesterday = vn(Date.now() - DAY).weekday
  // Mở 23:59 hôm qua tới 23:59 hôm nay. Hôm nay không có khung nào.
  check(await save({ weekly: [weekly(yesterday, '23:59-23:59')] }))
  await accepted()
  check(await save({ weekly: [weekly(yesterday, '00:01-00:00')] }))
  await refused('DAY_OFF', /^Hôm nay quán nghỉ\. Nhận đơn lại lúc 00:01 /)

  // Thứ Bảy 09/01/2027, 18:00 tới 02:00 sáng Chủ nhật.
  const hours = { weekly: [weekly(6, '18:00-02:00')] }
  for (const [time, state] of [['2027-01-09T17:59', 'OUTSIDE_HOURS'], ['2027-01-09T18:00', 'OPEN'], ['2027-01-10T01:59', 'OPEN'], ['2027-01-10T02:00', 'DAY_OFF']])
    assert.equal(check(await preview(hours, time)).state, state, time)
})

test('Ngày nghỉ: dùng được khi chưa có lịch tuần, nêu lý do và ngày bán lại', async () => {
  const today = vn().day
  check(await save({ specialDays: [special(today, ' Nghỉ Tết ')] }))
  const { reopensAt } = await refused('DAY_OFF', /^Hôm nay quán nghỉ \(Nghỉ Tết\)\. Nhận đơn lại lúc 00:00 ngày mai\.$/)
  assert.equal(reopensAt, at(vn(Date.now() + DAY).day + 'T00:00'))
  // Giờ riêng trong ngày thay cho lịch tuần đang đóng.
  check(await save({ weekly: everyDay(elsewhereToday()), specialDays: [special(today, null, '00:00-00:00')] }))
  await accepted()
  const status = check(await preview({ weekly: everyDay('18:00-02:00'), specialDays: [special(today, 'Nghỉ')] }, today + 'T01:00'))
  assert.equal(status.state, 'OPEN', 'khung của hôm trước vẫn chạy hết')
})

test('Thu ngân tạm ngừng rồi mở lại, có ghi ai làm và lúc nào', async () => {
  const token = manager({ roleId: CASHIER_ROLE, shop: HOURS_SHOP })
  const paused = check(await pause({ reason: ' Máy xay hỏng ' }, token))
  assert.deepEqual([paused.current.state, paused.pause.reason, paused.pause.pausedBy, paused.pause.resumeAt], ['PAUSED', 'Máy xay hỏng', 'Quản lý test', null])
  assert.ok(Math.abs(paused.pause.pausedAt - Date.now()) < MINUTE && Math.abs(paused.now - Date.now()) < MINUTE)
  await refused('PAUSED', /^Quán đang tạm ngừng nhận đơn \(Máy xay hỏng\)\. Vui lòng hỏi nhân viên\.$/)
  check(await pause({ reason: 'Máy xay hỏng' }, token))
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_order_pause WHERE shop_id=${HOURS_SHOP}`), 1, 'bấm lại không ghi thêm')

  const until = Date.now() + 30 * MINUTE
  const timed = check(await pause({ reason: 'Quán đang đông', resumeAt: until }))
  assert.ok(timed.pause.resumeAt >= until && timed.pause.resumeAt < until + MINUTE)
  await refused('PAUSED', new RegExp(`\\(Quán đang đông\\)\\. Nhận đơn lại lúc ${vn(timed.pause.resumeAt).time} `))
  const open = check(await resume(token))
  assert.deepEqual([open.current, open.pause], [{ state: 'OPEN' }, null])
  assert.deepEqual(check(await resume(token)).current, { state: 'OPEN' })
  await accepted()
  assert.deepEqual(sql(`SELECT reason,active_marker,paused_by IS NOT NULL,resumed_by IS NOT NULL,resumed_at IS NOT NULL,paused_by=1,resumed_by=1
    FROM yshop_store_order_pause WHERE shop_id=${HOURS_SHOP} ORDER BY id`),
  [['Máy xay hỏng', 'NULL', '1', '1', '1', '0', '1'], ['Quán đang đông', 'NULL', '1', '1', '1', '1', '0']])
})

test('Tạm ngừng tự hết giờ thì nhận đơn lại, không cần ai bấm', async () => {
  check(await pause({ resumeAt: Date.now() + 30 * MINUTE }))
  sql(`UPDATE yshop_store_order_pause SET paused_at='${vn(Date.now() - 60 * MINUTE).day} 00:00:00', resume_at='${vn(Date.now() - DAY).day} 10:00:00' WHERE shop_id=${HOURS_SHOP}`)
  await accepted()
  assert.equal(check(await desk()).pause, null)
  check(await pause())
  assert.deepEqual(sql(`SELECT resumed_by,resumed_at=resume_at FROM yshop_store_order_pause WHERE shop_id=${HOURS_SHOP} ORDER BY id LIMIT 1`), [['NULL', '1']], 'ghi là tự mở lại')
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_order_pause WHERE shop_id=${HOURS_SHOP} AND active_marker=1`), 1)
})

test('Nhiều người bấm tạm ngừng cùng lúc vẫn chỉ có một lần đang hiệu lực', async () => {
  const results = await Promise.all(Array.from({ length: 8 }, (_, i) => i % 4 === 3 ? resume() : pause({ reason: 'Lý do ' + i })))
  results.forEach(result => check(result))
  check(await pause({ reason: 'Chốt' }))
  assert.deepEqual(sql(`SELECT reason FROM yshop_store_order_pause WHERE shop_id=${HOURS_SHOP} AND active_marker=1`), [['Chốt']])
})

test('Gửi lặp sau giờ đóng trả lại đúng đơn cũ, đơn mới thì bị từ chối', async () => {
  const item = drink(); const placed = await order(item); const first = check(placed)
  // Đơn giao hàng chỉ đặt được ở chi nhánh mẫu, nên đặt ở đó rồi chuyển sang chi nhánh của test.
  const parcel = product({ price: 35000 }); const requestId = uid()
  const sent = check(await delivery(parcel, { shopId: SHOP, requestId }))
  sql(`UPDATE yshop_store_order SET shop_id=${HOURS_SHOP} WHERE order_id='${sent.orderId}'`)
  for (const close of [closeByHours, pause]) {
    check(await resume()); await close()
    assert.deepEqual(check(await again(placed)), first)
    assert.deepEqual(check(await delivery(parcel, { requestId })), sent)
    check(await app('POST', '/store/table/orders', { body: { ...placed.body, expectedTotal: '1' } }), 409)
    check(await app('POST', '/store/table/orders', { body: { ...placed.body, requestId: uid() } }), CLOSED)
    check(await delivery(parcel), CLOSED)
  }
  assert.equal(ordersOf(item), 1); assert.equal(ordersOf(parcel), 1)
  assert.deepEqual(stockOf(item), { product: 49, sku: 49 })
})

test('Khách gửi lại một đơn bị từ chối lúc đóng cửa thì đặt được khi quán mở lại', async () => {
  check(await pause()); const placed = await order(); check(placed, CLOSED)
  check(await resume()); const created = check(await again(placed))
  assert.deepEqual(check(await again(placed)), created)
})

test('Đơn đã nhận vẫn xem biên nhận, pha, thu tiền và hủy khi quán đóng', async () => {
  const [placed, other] = [await order(), await order()]; [placed, other].forEach(result => check(result))
  await closeByHours(); check(await pause())
  const receipt = async () => check(await app('POST', '/store/table/orders/receipt', { body: { orderId: placed.orderId, requestId: placed.requestId } }))
  assert.equal((await receipt()).preparationStatus, 'PENDING')
  check(await act(placed, 'cash', { amount: '30000' }))
  for (const preparationStatus of ['PREPARING', 'READY', 'COMPLETED']) check(await act(placed, 'prepare', { preparationStatus }))
  const { preparationStatus, paymentStatus } = await receipt()
  assert.deepEqual([preparationStatus, paymentStatus], ['COMPLETED', 'PAID'])
  check(await act(other, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus: 'UNPAID', expectedPreparationStatus: 'PENDING' }))
})

test('Quầy vẫn bán khi ngoài giờ và tạm ngừng, chỉ dừng khi chi nhánh tắt hoạt động', async () => {
  await closeByHours(); check(await pause())
  const item = drink(); const place = table(HOURS_SHOP)
  check(await counter(item)); check(await counter(item, { serviceMode: 'DINE_IN', tableId: place.id }))
  assert.equal(ordersOf(item), 2)
  sql(`UPDATE yshop_store_shop SET status=0 WHERE id=${HOURS_SHOP}`)
  check(await counter(item), 1009000105)
  // Chi nhánh tắt hẳn thì khách nhận lỗi như trước, không được hứa giờ mở lại.
  const refusedOrder = await order(item, { at: place }); check(refusedOrder, 404); assert.doesNotMatch(refusedOrder.msg, /Nhận đơn lại/)
})

test('Lưu rồi đọc lại đúng lịch, giữ khung giờ khi tắt lịch tuần, báo khi người khác vừa sửa', async () => {
  const day = vn(Date.now() + 3 * DAY).day
  const saved = check(await save({ weekly: [weekly(1, '17:00-02:00', '07:00-11:00')], specialDays: [special(day, 'Nghỉ lễ'), special(vn().day, null, '08:00-12:00')] }))
  assert.deepEqual(saved.hours, { weeklyEnabled: true, weekly: [weekly(1, '07:00-11:00', '17:00-02:00')], specialDays: [special(vn().day, null, '08:00-12:00'), special(day, 'Nghỉ lễ')] })
  assert.equal(saved.version, 1); assert.ok(saved.updatedBy && Math.abs(saved.updatedAt - Date.now()) < MINUTE)
  assert.deepEqual(check(await config()), saved)
  check(await save({}, { version: 0 }), 409)
  const off = check(await save({ ...saved.hours, weeklyEnabled: false, specialDays: [] }))
  assert.deepEqual([off.version, off.hours.weekly, off.current], [2, saved.hours.weekly, { state: 'OPEN' }])
  // Tạm ngừng không làm hỏng bản đang sửa của quản lý.
  check(await pause()); check(await resume())
  check(await save(saved.hours, { version: 2 }))
  const both = await Promise.all([1, 2, 3, 4].map(() => save(saved.hours, { version: 3 })))
  assert.deepEqual(both.map(result => result.code).sort(), [0, 409, 409, 409])
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_hours_window WHERE shop_id=${HOURS_SHOP}`), 3)
})

for (const [name, hours] of [
  ['lịch tuần trống', { weekly: [] }], ['khung chồng nhau', { weekly: [weekly(1, '07:00-12:00', '11:00-13:00')] }],
  ['khung qua đêm rồi còn khung sau', { weekly: [weekly(1, '07:00-02:00', '18:00-20:00')] }], ['giờ sai', { weekly: [weekly(1, '7:00-24:00')] }],
  ['thứ sai', { weekly: [weekly(8, '07:00-22:00')] }], ['một thứ hai lần', { weekly: [weekly(1, '07:00-08:00'), weekly(1, '09:00-10:00')] }],
  ['ngày không có thật', { specialDays: [special('2027-02-30')] }], ['ngày đã qua', { specialDays: [special('2020-01-01')] }],
  ['ngày quá xa', { specialDays: [special('2099-01-01')] }], ['trùng ngày', { specialDays: [special(vn().day), special(vn().day)] }],
  ['ghi chú xuống dòng', { specialDays: [special(vn().day, 'a\nb')] }], ['quá nhiều khung', { weekly: [weekly(1, ...Array.from({ length: 7 }, (_, i) => `0${i}:00-0${i}:30`))] }],
]) test('Không lưu lịch sai: ' + name, async () => {
  const result = await save(hours, { version: 0 }); check(result, 400); assert.ok(result.msg)
  check(await preview(hours), 400)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_hours_window WHERE shop_id=${HOURS_SHOP}`), 0)
})

test('Không tạm ngừng với lý do trống hoặc giờ mở lại vô lý', async () => {
  for (const body of [{ reason: '  ' }, { reason: null }, { reason: 'a\nb' }, { reason: 'a'.repeat(121) }, { resumeAt: Date.now() - MINUTE }, { resumeAt: Date.now() + 8 * DAY }, { resumeAt: -1 }])
    check(await pause(body), 400)
  assert.deepEqual(check(await desk()).current, { state: 'OPEN' })
})

test('Quyền: thu ngân chỉ tạm ngừng, pha chế không làm được gì, chi nhánh khác bị chặn', async () => {
  const cashierHere = manager({ roleId: CASHIER_ROLE, shop: HOURS_SHOP })
  check(await desk(cashierHere)); check(await config(cashierHere), 403); check(await save({}, { token: cashierHere }), 403); check(await preview({}, undefined, cashierHere), 403)
  for (const call of [desk, pause.bind(null, {}), resume]) check(await call(barista), 403)
  // Quản lý sửa được chi nhánh mình, không sửa được chi nhánh khác.
  const mine = manager({ shop: HOURS_SHOP }); const other = manager()
  check(await save({ weekly: everyDay('00:00-00:00') }, { token: mine })); check(await config(mine))
  // Thu ngân không có quyền sửa lịch, nên thử quyền theo chi nhánh của quầy bằng thu ngân chi nhánh mẫu.
  for (const result of [await config(other), await save({}, { token: other }), await preview({}, undefined, other),
    await desk(cashier), await resume(cashier)]) check(result, 403)
  check(await pause({}, cashier), 403)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_order_pause WHERE shop_id=${HOURS_SHOP}`), 0)
  for (const call of [() => config(null), () => desk(null), () => pause({}, null)]) assert.equal((await call()).code, 401)
  check(await config(owner, 2_000_000_001), 404); check(await desk(owner, 2_000_000_001), 404)
  assert.equal(one(`SELECT version FROM yshop_store_hours WHERE shop_id=${HOURS_SHOP}`), '1')
})
