// Thông tin người bán, chính sách và dấu đồng ý của khách trước khi gửi đơn (PL-01).
import test, { beforeEach } from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { SHOP, admin, app, staff, manager, product, table, tableOrder, sql, one, num, uid, stockOf } from './lib.mjs'

const [owner, cashier, barista] = await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
const NOT_AGREED = 1009000111
/** Chi nhánh riêng của tệp này, có trong VND_PILOT_SHOP_IDS. Chi nhánh mẫu dùng chung nên không bao giờ công bố ở đó. */
const POLICY_SHOP = 99000072
sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,distance,min_price,delivery_price,notice,status,admin_id)
  SELECT ${POLICY_SHOP},'QA chính sách','0900000072',images,'72 Lê Lợi',address_map,start_time,end_time,lng,lat,distance,min_price,delivery_price,notice,1,'' FROM yshop_store_shop WHERE id=${SHOP}
  ON DUPLICATE KEY UPDATE status=1`)
beforeEach(() => sql(`DELETE FROM yshop_store_policy WHERE shop_id=${POLICY_SHOP}`))

const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const text = { sellerName: 'Hộ kinh doanh Test', sellerAddress: '72 Lê Lợi', registrationNo: '8000000072', phone: '0900 000 072', email: 'quan@example.com', platformNotice: '',
  paymentTerms: 'Giá đã gồm thuế.\nTrả tại quầy.', refundTerms: 'Hoàn trong 3 ngày.', mutualTerms: 'Hai bên.', complaintTerms: 'Báo tại quầy.', privacyTerms: 'Không cần tên.' }
const config = (token = owner, shopId = POLICY_SHOP) => admin('GET', `/store/policy/config?shopId=${shopId}`, { token })
const publish = (change = {}, { token = owner, shopId = POLICY_SHOP, revision = 0 } = {}) => admin('POST', '/store/policy/publish', { token, body: { shopId, revision, ...text, ...change } })
const read = id => app('GET', `/store/policy?id=${id}`)
const shopOf = async () => check(await app('GET', `/store/getShop?shop_id=${POLICY_SHOP}`))
async function order({ policyId, item = product({ shop: POLICY_SHOP }), at = table(POLICY_SHOP), requestId = uid(), note } = {}) {
  const body = { token: at.token, requestId, expectedTotal: '30000', items: [{ productId: item.id, sku: item.sku, quantity: 1, ...(note ? { note } : {}) }], ...(policyId === undefined ? {} : { policyId }) }
  return { ...await app('POST', '/store/table/orders', { body }), requestId, item, at }
}
const agreedOf = ({ data }) => one(`SELECT IFNULL(guest_policy_id,'-') FROM yshop_store_order WHERE order_id='${data.orderId}'`)
const receipt = async ({ data, requestId }) => check(await app('POST', '/store/table/orders/receipt', { body: { orderId: data.orderId, requestId } }))

test('Chưa công bố thì khách đặt như trước và Admin gợi ý tên, địa chỉ của chi nhánh', async () => {
  const empty = check(await config())
  assert.deepEqual([empty.current, empty.shopName, empty.shopAddress, empty.shopPhone], [null, 'QA chính sách', '72 Lê Lợi', '0900000072'])
  assert.ok(!('policyId' in await shopOf()))
  for (const policyId of [undefined, 1]) { const placed = await order({ policyId }); check(placed); assert.equal(String(agreedOf(placed)), '-'); assert.ok(!('policyId' in await receipt(placed))) }
})

test('Đã công bố thì phải đồng ý đúng bản đang áp dụng, và đơn lưu bản đó', async () => {
  const first = check(await publish()); assert.equal((await shopOf()).policyId, first.id)
  const item = product({ shop: POLICY_SHOP }); const before = stockOf(item)
  for (const policyId of [undefined, first.id + 1000]) check(await order({ policyId, item }), NOT_AGREED)
  assert.deepEqual(stockOf(item), before, 'đơn bị từ chối không giữ tồn')
  const placed = await order({ policyId: first.id, item }); check(placed)
  assert.equal(Number(agreedOf(placed)), first.id); assert.equal((await receipt(placed)).policyId, first.id)
})

test('Công bố bản mới thì khách phải đồng ý lại, đơn cũ vẫn mở đúng bản cũ', async () => {
  const first = check(await publish()); const old = await order({ policyId: first.id }); check(old)
  const second = check(await publish({ refundTerms: 'Hoàn trong 5 ngày.' }, { revision: 1 }))
  assert.deepEqual([second.revision, second.id > first.id], [2, true])
  check(await order({ policyId: first.id }), NOT_AGREED); check(await order({ policyId: second.id }))
  assert.equal(check(await read((await receipt(old)).policyId)).content.refundTerms, 'Hoàn trong 3 ngày.')
  assert.equal(check(await read(second.id)).content.refundTerms, 'Hoàn trong 5 ngày.')
})

test('Gửi lại đơn đã nhận vẫn ra đơn cũ dù chính sách vừa đổi', async () => {
  const first = check(await publish()); const placed = await order({ policyId: first.id }); check(placed)
  check(await publish({ mutualTerms: 'Bản mới.' }, { revision: 1 }))
  const again = await order({ policyId: first.id, item: placed.item, at: placed.at, requestId: placed.requestId })
  assert.equal(check(again).orderId, placed.data.orderId)
})

test('Khách đọc được chính sách, không thấy tên nhân viên công bố', async () => {
  const { id } = check(await publish()); const shown = check(await read(id))
  assert.deepEqual([shown.content.sellerName, shown.content.paymentTerms, shown.content.platformNotice, shown.publishedBy], [text.sellerName, text.paymentTerms, null, null])
  assert.ok(check(await config()).current.publishedBy); check(await read(999999999), 404)
})

test('Hai quản lý cùng công bố chỉ một người được nhận, không đổi gì thì không ra bản mới', async () => {
  const results = await Promise.all(Array.from({ length: 6 }, (_, i) => publish({ mutualTerms: 'Người ' + i })))
  assert.deepEqual(results.map(({ code }) => code).sort(), [0, 409, 409, 409, 409, 409])
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_policy WHERE shop_id=${POLICY_SHOP}`), 1)
  const { current } = check(await config()); check(await publish({}, { revision: 0 }), 409)
  assert.equal(check(await publish(current.content, { revision: 1 })).id, current.id)
})

test('Thiếu phần bắt buộc hoặc còn chỗ chưa điền thì không công bố được', async () => {
  for (const change of [{ sellerName: ' ' }, { phone: 'gọi quầy' }, { phone: '' }, { email: 'sai' }, { privacyTerms: '' }, { refundTerms: 'Hoàn trong [điền số] ngày' },
    { refundTerms: 'Hoàn trong [ĐIỀN SỐ] ngày' }, { sellerAddress: 'a\nb' }, { paymentTerms: 'x'.repeat(4001) }]) check(await publish(change), 400)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_policy WHERE shop_id=${POLICY_SHOP}`), 0)
})

test('Thu ngân, pha chế và quản lý chi nhánh khác không công bố được', async () => {
  const elsewhere = manager({ roleId: 91001, shop: SHOP })
  for (const token of [cashier, barista]) check(await publish({}, { token }), 403)
  const denied = await publish({}, { token: elsewhere }); assert.notEqual(denied.code, 0)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_policy WHERE shop_id=${POLICY_SHOP}`), 0)
})

test('Đơn giao hàng cũng phải đồng ý', async () => {
  const { id } = check(await publish()); const item = product({ shop: POLICY_SHOP, price: 35000 })
  const send = policyId => app('POST', '/store/delivery/orders', { body: { shopId: POLICY_SHOP, destinationId: 'vn-pilot-boundary', requestId: uid(), expectedTotal: '85000', items: [{ productId: item.id, sku: item.sku, quantity: 2 }], policyId } })
  check(await send(undefined), NOT_AGREED); check(await send(id + 1000), NOT_AGREED)
  check(await send(id), 503) // qua bước đồng ý. Tuyến giao mô phỏng chỉ có ở chi nhánh mẫu nên dừng ở bước tính tuyến
})

test('Xóa ghi chú theo yêu cầu của khách giữ nguyên món, tiền và tồn', async () => {
  const placed = await order({ note: 'Dị ứng đậu phộng' }); check(placed)
  const id = num(`SELECT id FROM yshop_store_order WHERE order_id='${placed.data.orderId}'`)
  check(await admin('PUT', '/order/store-order/guest-prepare', { token: owner, body: { id, shopId: POLICY_SHOP, preparationStatus: 'PREPARING' } }))
  const before = await receipt(placed); assert.equal(before.items[0].note, 'Dị ứng đậu phộng')
  const script = readFileSync(new URL('../../yshop-drink-boot3/script/ops/xoa-ghi-chu-khach.sql', import.meta.url), 'utf8')
  const run = code => sql(`SET @ma_don='${code}'; ${script}`)
  const stock = stockOf(placed.item); run('f'.repeat(32)); assert.equal((await receipt(placed)).items[0].note, 'Dị ứng đậu phộng')
  run(placed.data.orderId); run(placed.data.orderId)
  const { note, ...line } = before.items[0]
  assert.deepEqual(await receipt(placed), { ...before, items: [line] }); assert.deepEqual(stockOf(placed.item), stock)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_guest_label_job WHERE order_id=${id} AND note IS NOT NULL`), 0)
})
