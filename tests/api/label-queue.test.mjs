// Hàng chờ in tem: lọc theo đơn để in cả đơn, và lượt in của từng tem khi hai máy cùng bấm (PRN-06).
import test from 'node:test'
import assert from 'node:assert/strict'
import { SHOP, admin, staff, manager, product, table, tableOrder, sql, num } from './lib.mjs'

const [owner, barista, cashier] = await Promise.all(['admin', 'vnbarista', 'vncashier'].map(staff))
const base = '/order/store-order/'
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }

function branch() {
  const id = product().id
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${id},'QA ${id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,'' FROM yshop_store_shop WHERE id=${SHOP}`)
  return id
}
/** Đơn đã nhận pha nên có tem. Tem và đơn được chuyển sang chi nhánh riêng của test. */
async function brewing(shopId, items) {
  const at = table(); const order = await tableOrder({ at, items }); check(order)
  check(await admin('PUT', base + 'guest-prepare', { token: owner, body: { id: order.id, shopId: SHOP, preparationStatus: 'PREPARING' } }))
  sql(`UPDATE yshop_store_order SET shop_id=${shopId} WHERE id=${order.id}; UPDATE yshop_store_guest_label_job SET shop_id=${shopId} WHERE order_id=${order.id};
    UPDATE yshop_store_table SET shop_id=${shopId} WHERE id=${at.id}`)
  return order
}
const queue = async (query, token = owner) => admin('GET', `${base}guest-label-queue?${new URLSearchParams({ pageNo: 1, pageSize: 100, ...query })}`, { token })
const change = (job, shopId, action, { token = owner, attempt = job.attempt, reason } = {}) =>
  admin('PUT', base + 'guest-label-state', { token, body: { id: job.id, shopId, attempt, action, reason } })
const cups = page => page.list.map(job => job.cupNumber)

test('Lọc theo đơn trả đủ ly kể cả khi đơn bị cắt giữa hai trang', async () => {
  const shopId = branch(); const [tea, coffee] = [product(), product()]
  const first = await brewing(shopId, [{ item: tea, quantity: 7 }])
  const second = await brewing(shopId, [{ item: tea, quantity: 5, note: 'Ít đá' }, { item: coffee, quantity: 3 }])

  // Trang 10 dòng cắt đơn thứ hai sau ly 3. Danh sách chung vẫn như cũ.
  const page = check(await queue({ shopId, pageSize: 10 }))
  assert.equal(page.total, 15); assert.deepEqual(page.list.map(job => job.orderId === first.id), [...Array(7).fill(true), ...Array(3).fill(false)])

  const whole = check(await queue({ shopId, orderId: second.id }))
  assert.equal(whole.total, 8); assert.deepEqual(cups(whole), [1, 2, 3, 4, 5, 6, 7, 8])
  assert.ok(whole.list.every(job => job.orderId === second.id && job.totalCups === 8 && job.status === 'PENDING'))
  assert.deepEqual(whole.list.map(job => job.note ?? null), [...Array(5).fill('Ít đá'), null, null, null])
  const parts = [check(await queue({ shopId, orderId: second.id, pageSize: 5 })), check(await queue({ shopId, orderId: second.id, pageSize: 5, pageNo: 2 }))]
  assert.deepEqual(parts.map(part => part.total), [8, 8]); assert.deepEqual(parts.flatMap(cups), [1, 2, 3, 4, 5, 6, 7, 8])

  check(await queue({ shopId, orderId: 0 }), 400)
})

test('Lọc theo đơn không vượt chi nhánh, đơn đã hủy không còn tem', async () => {
  const [shopId, other] = [branch(), branch()]; const order = await brewing(shopId, [{ item: product(), quantity: 2 }])
  assert.deepEqual(check(await queue({ shopId: other, orderId: order.id })), { list: [], total: 0 })
  check(await queue({ shopId, orderId: order.id }, manager({ shop: other })), 403)
  check(await queue({ shopId, orderId: order.id }, cashier), 403)
  sql(`UPDATE yshop_store_order SET status=-2 WHERE id=${order.id}`)
  assert.equal(check(await queue({ shopId, orderId: order.id })).total, 0)
})

test('Hai máy cùng in một đơn: mỗi tem chỉ một máy nhận được lượt', async () => {
  const shopId = branch(); const order = await brewing(shopId, [{ item: product(), quantity: 6 }])
  const jobs = check(await queue({ shopId, orderId: order.id })).list
  const claims = await Promise.all(jobs.flatMap(job => [change(job, shopId, 'CLAIM'), change(job, shopId, 'CLAIM')]))
  for (let i = 0; i < claims.length; i += 2) assert.deepEqual([claims[i].code, claims[i + 1].code].sort((a, b) => a - b), [0, 409])
  const after = check(await queue({ shopId, orderId: order.id })).list
  assert.ok(after.every(job => job.status === 'UNKNOWN' && job.attempt === 1))
  assert.equal(num(`SELECT COUNT(*) FROM yshop_store_guest_label_event WHERE action='CLAIM' AND job_id IN (${jobs.map(job => job.id)})`), 6)

  // Xác nhận theo lần in cũ bị từ chối. In lại đúng một tem không đụng tới các tem khác.
  check(await change(after[0], shopId, 'CONFIRM', { attempt: 0 }), 409)
  check(await change(after[2], shopId, 'RETRY'), 400)
  assert.deepEqual(check(await change(after[2], shopId, 'RETRY', { reason: 'Kẹt giấy' })), { id: after[2].id, status: 'UNKNOWN', attempt: 2 })
  check(await change(after[2], shopId, 'CONFIRM'), 409)
  check(await change(after[4], shopId, 'FAIL', { reason: 'Hết giấy' }))
  for (const job of [after[0], after[1], after[3], after[5]]) check(await change(job, shopId, 'CONFIRM'))
  const state = Object.fromEntries(check(await queue({ shopId, orderId: order.id })).list.map(job => [job.cupNumber, `${job.status} ${job.attempt}`]))
  assert.deepEqual(state, { 1: 'PRINTED 1', 2: 'PRINTED 1', 3: 'UNKNOWN 2', 4: 'PRINTED 1', 5: 'FAILED 1', 6: 'PRINTED 1' })
})

test('Pha chế của chi nhánh đọc và nhận lượt được tem của đơn', async () => {
  const item = product(); const order = await tableOrder({ items: [{ item, quantity: 2 }] }); check(order)
  check(await admin('PUT', base + 'guest-prepare', { token: barista, body: { id: order.id, shopId: SHOP, preparationStatus: 'PREPARING' } }))
  const [job] = check(await queue({ shopId: SHOP, orderId: order.id }, barista)).list
  assert.equal(check(await change(job, SHOP, 'CLAIM', { token: barista })).attempt, 1)
})
