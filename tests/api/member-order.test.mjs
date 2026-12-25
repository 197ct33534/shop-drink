// Luồng khách thành viên: đơn hàng, voucher, địa chỉ, số dư, điểm.
import test from 'node:test'
import assert from 'node:assert/strict'
import { SHOP, app, admin, member, memberToken, num, one, product, sql, staff, stockOf, uid,
  plainProduct, legacyPlainProduct, plainVariant, PLACEHOLDER_TEXT } from './lib.mjs'

const DELIVERY_FEE = num(`SELECT delivery_price FROM yshop_store_shop WHERE id=${SHOP}`)
const parallel = (times, action) => Promise.all(Array.from({ length: times }, (_, index) => action(index)))
const order = (token, items, extra = {}) => app('POST', '/order/create', { token, body: {
  shopId: String(SHOP), orderType: 'takein', gettime: 0, payType: 'yue', remark: '', couponId: '', addressId: '',
  productId: items.map(({ item }) => String(item.id)), spec: items.map(({ item }) => item.sku),
  number: items.map(({ quantity = 1 }) => String(quantity)), ...extra } })
const row = orderId => {
  const [id, total, pay, postage, paid, status, refund, totalNum] = sql(`SELECT id,total_price,pay_price,pay_postage,paid,status,refund_status,total_num
    FROM yshop_store_order WHERE order_id='${orderId}'`)[0]
  return { id: Number(id), total: Number(total), pay: Number(pay), postage: Number(postage), paid, status, refund, totalNum: Number(totalNum) }
}
const ordersOf = user => num(`SELECT COUNT(*) FROM yshop_store_order WHERE uid=${user.id} AND deleted=0`)
const moneyOf = user => num(`SELECT now_money FROM yshop_user WHERE id=${user.id}`)
const pointsOf = user => num(`SELECT integral FROM yshop_user WHERE id=${user.id}`)
const payFor = (token, orderId) => app('POST', '/order/pay', { token, body: { uni: orderId, paytype: 'yue', from: 'h5' } })
const customer = options => { const user = member(options); return { user, token: memberToken(user) } }

function coupon(user, { value = 5000, least = 0, status = 0, shop = SHOP, type = 0, start = '-1', end = '1' } = {}) {
  const code = uid()
  sql(`INSERT INTO yshop_coupon_user (shop_id,title,least,value,start_time,end_time,type,user_id,status,coupon_id,exchange_code,create_time)
    VALUES ('${shop}','Voucher test',${least},${value},DATE_ADD(NOW(),INTERVAL ${start} DAY),DATE_ADD(NOW(),INTERVAL ${end} DAY),${type},${user.id},${status},0,'${code}',NOW())`)
  return num(`SELECT id FROM yshop_coupon_user WHERE exchange_code='${code}'`)
}
const couponStatus = id => one(`SELECT status FROM yshop_coupon_user WHERE id=${id}`)
function address(user, name = 'Nguyễn Thị Ánh') {
  const tag = uid()
  sql(`INSERT INTO yshop_user_address (uid,real_name,address,phone,detail,post_code,is_default,create_time)
    VALUES (${user.id},'${name}','Phường Bến Nghé','0912345678','12 Lê Lợi','${tag.slice(0, 20)}',0,NOW())`)
  return num(`SELECT id FROM yshop_user_address WHERE post_code='${tag.slice(0, 20)}'`)
}
function reward({ score = 100, stock = 10 } = {}) {
  const title = 'Quà ' + uid()
  sql(`INSERT INTO yshop_score_product (title,image,images,\`desc\`,score,stock,sales,is_switch) VALUES ('${title}','','','',${score},${stock},0,1)`)
  return num(`SELECT id FROM yshop_score_product WHERE title='${title}'`)
}
const redeem = (token, productId, addressId, quantity) => app('POST', '/score-order/submit', { token,
  body: { productId: String(productId), addressId: String(addressId), num: quantity === undefined ? undefined : String(quantity) } })

test('Đơn đến lấy: đúng tổng tiền, trừ kho, trả bằng số dư đúng một lần', async () => {
  const { user, token } = customer({ money: 100000 }); const item = product({ price: 30000, stock: 5 })
  const created = await order(token, [{ item, quantity: 2 }])
  assert.equal(created.code, 0, created.msg)
  assert.deepEqual(row(created.data.orderId), { ...row(created.data.orderId), total: 60000, pay: 60000, postage: 0, paid: '0', totalNum: 2 })
  assert.deepEqual(stockOf(item), { product: 3, sku: 3 })
  assert.equal((await payFor(token, created.data.orderId)).code, 0)
  assert.equal(moneyOf(user), 40000)
  assert.notEqual((await payFor(token, created.data.orderId)).code, 0)
  assert.equal(moneyOf(user), 40000)
  const detail = await app('GET', '/order/detail/' + created.data.orderId, { token })
  assert.equal(detail.data.cartInfo.length, 1)
})

// App thành viên gửi quy cách rỗng cho món không có tùy chọn. App mở từ trước khi nâng cấp còn gửi giá trị giữ chỗ.
for (const [name, make, spec] of [
  ['lưu qua trang quản trị', plainProduct, ''],
  ['lưu từ trước khi Việt hóa', legacyPlainProduct, ''],
  ['app còn gửi giá trị giữ chỗ cũ', legacyPlainProduct, '默认'],
]) test(`Món không có tùy chọn (${name}): đặt, xem đơn và hủy như mọi món, đơn không ghi quy cách`, async () => {
  const { token } = customer(); const item = { ...await make(), sku: spec }
  const left = () => [...plainVariant(item)[0].slice(1), one(`SELECT stock FROM yshop_store_product WHERE id=${item.id}`)]
  const created = await order(token, [{ item, quantity: 2 }])
  assert.equal(created.code, 0, created.msg)
  assert.equal(row(created.data.orderId).total, 50000)
  assert.deepEqual(left(), ['7', '2', '7'])
  const detail = await app('GET', '/order/detail/' + created.data.orderId, { token })
  assert.deepEqual(detail.data.cartInfo.map(line => [line.title, line.spec]), [[item.title, '']])
  assert.doesNotMatch(JSON.stringify(detail.data.cartInfo), PLACEHOLDER_TEXT)
  assert.equal((await app('POST', '/order/cancel', { token, body: { id: created.data.orderId } })).code, 0)
  assert.deepEqual(left(), ['9', '0', '9'])
})

test('Đơn giao hàng cộng phí giao và dùng địa chỉ của chính khách', async () => {
  const { user, token } = customer(); const item = product({ price: 40000 })
  const created = await order(token, [{ item }], { orderType: 'takeout', addressId: String(address(user)) })
  assert.equal(created.code, 0, created.msg)
  const saved = row(created.data.orderId)
  assert.equal(saved.pay, 40000 + DELIVERY_FEE); assert.equal(saved.postage, DELIVERY_FEE)
})

test('8 khách đặt cùng lúc: đơn nào cũng có tiền và có trừ kho', async () => {
  const item = product({ price: 25000, stock: 50 }); const people = Array.from({ length: 8 }, () => customer())
  const results = await Promise.all(people.map(({ token }) => order(token, [{ item }])))
  for (const result of results) assert.equal(result.code, 0, result.msg)
  assert.deepEqual(results.map(result => row(result.data.orderId).pay), Array(8).fill(25000))
  assert.deepEqual(stockOf(item), { product: 42, sku: 42 })
})

test('Tồn kho 1, 8 khách đặt cùng lúc: chỉ một đơn được tạo', async () => {
  const item = product({ stock: 1 }); const people = Array.from({ length: 8 }, () => customer())
  const results = await Promise.all(people.map(({ token }) => order(token, [{ item }])))
  assert.equal(results.filter(result => result.code === 0).length, 1)
  assert.equal(people.reduce((sum, { user }) => sum + ordersOf(user), 0), 1)
  assert.deepEqual(stockOf(item), { product: 0, sku: 0 })
})

for (const [name, change] of [
  ['số lượng âm', { number: ['-1'] }], ['số lượng 0', { number: ['0'] }], ['số lượng lẻ', { number: ['1.5'] }],
  ['số lượng quá lớn', { number: ['1000'] }], ['thiếu số lượng', { number: [] }], ['thiếu quy cách', { spec: null }],
  ['giỏ rỗng', { productId: [], spec: [], number: [] }], ['không có món', { productId: null, spec: null, number: null }],
  ['quy cách không tồn tại', { spec: ['KHONG-CO'] }], ['quán không tồn tại', { shopId: '99999999' }],
  ['thiếu quán', { shopId: null }], ['loại đơn lạ', { orderType: 'abc' }], ['giờ lấy âm', { gettime: -5 }],
]) test(`Từ chối đơn có ${name}, không trừ kho, không báo lỗi hệ thống`, async () => {
  const { user, token } = customer(); const item = product()
  const result = await order(token, [{ item }], change)
  assert.notEqual(result.code, 0); assert.notEqual(result.code, 500, result.msg)
  assert.equal(ordersOf(user), 0); assert.deepEqual(stockOf(item), { product: 50, sku: 50 })
})

test('Hai dòng cùng món vượt tồn kho: không tạo đơn và không trừ kho dở dang', async () => {
  const { user, token } = customer(); const item = product({ stock: 3 })
  assert.notEqual((await order(token, [{ item, quantity: 2 }, { item, quantity: 2 }])).code, 0)
  assert.equal(ordersOf(user), 0); assert.deepEqual(stockOf(item), { product: 3, sku: 3 })
})

test('Từ chối món của quán khác và món đang ẩn', async () => {
  const { user, token } = customer()
  for (const item of [product({ shop: 2 }), product({ show: 0 })]) assert.notEqual((await order(token, [{ item }])).code, 0)
  assert.equal(ordersOf(user), 0)
})

test('Voucher hợp lệ được trừ một lần và trả lại khi hủy đơn chưa trả tiền', async () => {
  const { user, token } = customer(); const item = product({ price: 60000 }); const id = coupon(user, { least: 50000 })
  const created = await order(token, [{ item }], { couponId: String(id) })
  assert.equal(created.code, 0, created.msg)
  assert.equal(row(created.data.orderId).pay, 55000); assert.equal(couponStatus(id), '1')
  assert.notEqual((await order(token, [{ item }], { couponId: String(id) })).code, 0)
  assert.equal((await app('POST', '/order/cancel', { token, body: { id: created.data.orderId } })).code, 0)
  assert.equal(couponStatus(id), '0'); assert.deepEqual(stockOf(item), { product: 50, sku: 50 })
})

for (const [name, options, extra = {}] of [
  ['đã dùng', { status: 1 }], ['hết hạn', { start: '-3', end: '-1' }], ['chưa đến ngày', { start: '1', end: '3' }],
  ['của quán khác', { shop: 2 }], ['chưa đủ giá trị đơn', { least: 999000 }], ['chỉ dành cho giao hàng', { type: 2 }],
]) test(`Từ chối voucher ${name}`, async () => {
  const { user, token } = customer(); const item = product(); const id = coupon(user, options)
  assert.notEqual((await order(token, [{ item }], { couponId: String(id), ...extra })).code, 0)
  assert.equal(ordersOf(user), 0); assert.deepEqual(stockOf(item), { product: 50, sku: 50 })
})

test('Từ chối voucher của khách khác', async () => {
  const owner = customer(); const other = customer(); const item = product(); const id = coupon(owner.user)
  assert.notEqual((await order(other.token, [{ item }], { couponId: String(id) })).code, 0)
  assert.equal(couponStatus(id), '0')
})

test('Voucher lớn hơn tiền món không làm tổng tiền âm', async () => {
  const { user, token } = customer(); const item = product({ price: 3000 })
  const created = await order(token, [{ item }], { couponId: String(coupon(user, { value: 5000 })) })
  if (created.code === 0) assert.equal(row(created.data.orderId).pay, 0)
})

test('Một voucher dùng cùng lúc 6 đơn: chỉ một đơn được giảm', async () => {
  const { user, token } = customer(); const item = product(); const id = coupon(user)
  const results = await parallel(6, () => order(token, [{ item }], { couponId: String(id) }))
  assert.equal(results.filter(result => result.code === 0).length, 1)
  assert.equal(ordersOf(user), 1)
})

test('Nhận voucher: không vượt số phát hành, không nhận khi tắt hoặc hết hạn', async () => {
  const create = (distribute, isSwitch, end) => { const code = uid(); sql(`INSERT INTO yshop_coupon (shop_id,title,is_switch,least,value,start_time,end_time,create_time,update_time,exchange_code,receive,distribute,instructions)
    VALUES ('${SHOP}','V ${code}',${isSwitch},0,1000,DATE_SUB(NOW(),INTERVAL 2 DAY),DATE_ADD(NOW(),INTERVAL ${end} DAY),NOW(),NOW(),'${code}',0,${distribute},'')`); return num(`SELECT id FROM yshop_coupon WHERE exchange_code='${code}'`) }
  const limited = create(2, 1, 1); const people = Array.from({ length: 6 }, () => customer())
  const results = await Promise.all(people.map(({ token }) => app('POST', '/coupon/receive', { token, body: { id: limited } })))
  assert.equal(results.filter(result => result.code === 0).length, 2)
  assert.equal(num(`SELECT receive FROM yshop_coupon WHERE id=${limited}`), 2)
  const { user, token } = customer()
  await parallel(4, () => app('POST', '/coupon/receive', { token, body: { id: create.once ??= create(100, 1, 1) } }))
  assert.equal(num(`SELECT COUNT(*) FROM yshop_coupon_user WHERE user_id=${user.id}`), 1)
  assert.notEqual((await app('POST', '/coupon/receive', { token, body: { id: create(10, 1, -1) } })).code, 0)
  assert.notEqual((await app('POST', '/coupon/receive', { token, body: { id: create(10, 0, 1) } })).code, 0)
})

test('Địa chỉ: không xem, sửa, xóa hay đặt mặc định địa chỉ của khách khác', async () => {
  const owner = customer(); const other = customer(); const id = address(owner.user)
  const current = () => sql(`SELECT uid,real_name,is_default,deleted+0 FROM yshop_user_address WHERE id=${id}`)[0].join('|')
  const before = current(); const item = product({ price: 40000 })
  assert.notEqual((await order(other.token, [{ item }], { orderType: 'takeout', addressId: String(id) })).code, 0)
  for (const [path, body] of [['/address/del/' + id], ['/address/default/set/' + id],
    ['/address/addAndEdit', { id: String(id), realName: 'Người khác', phone: '0987654321', detail: 'x', address: 'y', isDefault: 0 }]]) {
    await app('POST', path, { token: other.token, body }); assert.equal(current(), before, path)
  }
  const quantity = 1; const gift = reward()
  sql(`UPDATE yshop_user SET integral=500 WHERE id=${other.user.id}`)
  assert.notEqual((await redeem(other.token, gift, id, quantity)).code, 0)
  assert.equal((await app('POST', '/address/del/' + id, { token: owner.token })).code, 0)
  assert.notEqual(current(), before)
})

test('Trả bằng số dư: 5 đơn cùng lúc không tiêu quá số dư', async () => {
  const { user, token } = customer({ money: 50000 }); const item = product({ price: 30000 })
  const orders = []; for (let i = 0; i < 5; i++) orders.push((await order(token, [{ item }])).data.orderId)
  const results = await Promise.all(orders.map(id => payFor(token, id)))
  assert.equal(results.filter(result => result.code === 0).length, 1)
  assert.equal(moneyOf(user), 20000)
  assert.equal(orders.filter(id => row(id).paid === '1').length, 1)
})

test('Trả một đơn 5 lần cùng lúc: chỉ trừ tiền một lần', async () => {
  const { user, token } = customer({ money: 500000 }); const item = product({ price: 30000 })
  const { data } = await order(token, [{ item }])
  const results = await parallel(5, () => payFor(token, data.orderId))
  assert.equal(results.filter(result => result.code === 0).length, 1)
  assert.equal(moneyOf(user), 470000)
})

test('Hủy đơn hai lần cùng lúc: hoàn kho một lần', async () => {
  const { token } = customer(); const item = product({ stock: 10 }); const { data } = await order(token, [{ item, quantity: 2 }])
  await parallel(4, () => app('POST', '/order/cancel', { token, body: { id: data.orderId } }))
  assert.deepEqual(stockOf(item), { product: 10, sku: 10 })
})

test('Xác nhận nhận hàng: chỉ sau khi quán giao, điểm cộng một lần, không ghi đè số dư', async () => {
  const { user, token } = customer({ money: 30000 }); const item = product({ price: 30000 })
  sql(`UPDATE yshop_store_product SET give_integral=7 WHERE id=${item.id}`)
  const { data } = await order(token, [{ item }]); await payFor(token, data.orderId)
  const take = () => app('POST', '/order/take', { token, body: { uni: data.orderId } })
  assert.notEqual((await take()).code, 0); assert.equal(pointsOf(user), 0)
  sql(`UPDATE yshop_store_order SET status=1 WHERE order_id='${data.orderId}'`)
  await parallel(5, take)
  assert.equal(pointsOf(user), 7); assert.equal(moneyOf(user), 0); assert.equal(row(data.orderId).status, '3')
})

test('Yêu cầu hoàn tiền: phải đăng nhập, đúng chủ đơn và đơn đã trả tiền', async () => {
  const owner = customer({ money: 100000 }); const other = customer(); const item = product()
  const { data } = await order(owner.token, [{ item }])
  const refund = token => app('POST', '/order/refund', { token, body: { uni: data.orderId, text: 'Đặt nhầm' } })
  assert.equal((await refund()).code, 401)
  assert.notEqual((await refund(owner.token)).code, 0)
  await payFor(owner.token, data.orderId)
  assert.equal((await refund()).code, 401); assert.notEqual((await refund(other.token)).code, 0)
  assert.equal(row(data.orderId).refund, '0')
  assert.equal((await refund(owner.token)).code, 0); assert.equal(row(data.orderId).refund, '1')
})

test('Admin hoàn tiền: đơn chưa trả, số tiền sai và hoàn lần hai đều bị chặn', async () => {
  const { user, token } = customer({ money: 100000 }); const boss = await staff('admin')
  const item = product({ price: 30000, skus: [{ sku: 'M,Ít đá', price: 30000, stock: 10 }] })
  const { data } = await order(token, [{ item: { ...item, sku: 'M|Ít đá' } }])
  const refund = body => admin('POST', '/order/store-order/refund', { token: boss, body: { id: row(data.orderId).id, ...body } })
  assert.notEqual((await refund({ payPrice: 30000 })).code, 0); assert.equal(moneyOf(user), 100000)
  await payFor(token, data.orderId)
  for (const payPrice of [-1, 30001, null]) { const r = await refund({ payPrice }); assert.notEqual(r.code, 0); assert.notEqual(r.code, 500) }
  assert.equal(moneyOf(user), 70000)
  const results = await parallel(4, () => refund({ payPrice: 30000 }))
  assert.equal(results.filter(result => result.code === 0).length, 1, results.map(r => r.msg).join())
  assert.equal(moneyOf(user), 100000); assert.deepEqual(stockOf(item), { product: 10, sku: 10 })
})

test('Đổi điểm: trừ điểm và kho theo số lượng, từ chối số lượng sai, không âm điểm', async () => {
  const { user, token } = customer({ integral: 250 }); const at = address(user); const gift = reward({ score: 100, stock: 5 })
  const left = () => num(`SELECT stock FROM yshop_score_product WHERE id=${gift}`)
  for (const quantity of ['0', '-1', '1.5', 'abc', undefined]) {
    const result = await redeem(token, gift, at, quantity); assert.notEqual(result.code, 0, quantity); assert.notEqual(result.code, 500, quantity)
  }
  assert.notEqual((await redeem(token, gift, at, 3)).code, 0)
  assert.equal(pointsOf(user), 250); assert.equal(left(), 5)
  assert.equal((await redeem(token, gift, at, 2)).code, 0); assert.equal(pointsOf(user), 50); assert.equal(left(), 3)
})

test('Đổi điểm cùng lúc 5 lần: không vượt số điểm và tồn kho', async () => {
  const { user, token } = customer({ integral: 200 }); const at = address(user); const gift = reward({ score: 100, stock: 10 })
  const results = await parallel(5, () => redeem(token, gift, at, 1))
  assert.equal(results.filter(result => result.code === 0).length, 2)
  assert.equal(pointsOf(user), 0); assert.equal(num(`SELECT stock FROM yshop_score_product WHERE id=${gift}`), 8)
  assert.equal(num(`SELECT COUNT(*) FROM yshop_score_order WHERE uid=${user.id}`), 2)
})

test('Chi tiết đơn đổi điểm không tồn tại trả lỗi rõ ràng', async () => {
  const { token } = customer(); const result = await app('GET', '/score-order/detail?id=999999999', { token })
  assert.notEqual(result.code, 0); assert.notEqual(result.code, 500)
})

test('Danh sách đơn: loại lạ không gây lỗi hệ thống', async () => {
  const { token } = customer()
  for (const type of [-1, 0, 1, 2, 3, 4, 5, 6, 7, 99]) assert.notEqual((await app('GET', '/order/list?type=' + type, { token })).code, 500, 'type ' + type)
})

test('Số voucher ở trang cá nhân là số voucher còn dùng được', async () => {
  const { user, token } = customer(); coupon(user); coupon(user, { status: 1 }); coupon(user, { start: '-3', end: '-1' })
  assert.equal((await app('GET', '/member/user/get-info', { token })).data.couponCount, 1)
  assert.equal((await app('GET', `/coupon/count?shop_id=${SHOP}&type=1`, { token })).data, 1)
})

test('đơn giao hàng phải nằm trong bán kính của quán', async () => {
  const [[lat, lng, distance]] = sql(`SELECT lat,lng,distance FROM yshop_store_shop WHERE id=${SHOP}`)
  const item = product({ price: 60000 })
  const { user, token } = customer()
  const at = (degrees) => {
    const id = address(user)
    sql(`UPDATE yshop_user_address SET latitude='${Number(lat) + degrees}',longitude='${lng}' WHERE id=${id}`)
    return order(token, [{ item }], { orderType: 'takeout', addressId: String(id) })
  }
  // 1 độ vĩ khoảng 111 km
  assert.equal((await at((distance - 0.2) / 111.2)).code, 0)
  assert.equal((await at((Number(distance) + 0.2) / 111.2)).code, 1008007027)
})

test('quán tắt giao hàng thì không nhận đơn giao', async () => {
  // Tạo quán riêng để không ảnh hưởng các bộ test chạy cùng lúc
  const item = product({ price: 60000 })
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,distance,min_price,delivery_price,admin_id)
    SELECT ${item.id},'QA ${item.id}',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,1,0,min_price,delivery_price,''
    FROM yshop_store_shop WHERE id=${SHOP};
    UPDATE yshop_store_product SET shop_id=${item.id} WHERE id=${item.id}`)
  const { user, token } = customer()
  const created = await order(token, [{ item }], { shopId: String(item.id), orderType: 'takeout', addressId: String(address(user)) })
  assert.equal(created.code, 1008007026, created.msg)
})

test('không chọn voucher: app gửi couponId bằng 0 vẫn đặt được', async () => {
  const { token } = customer(); const item = product({ price: 30000 })
  for (const couponId of ['0', 0, '']) {
    const created = await order(token, [{ item }], { couponId })
    assert.equal(created.code, 0, `couponId=${JSON.stringify(couponId)}: ${created.msg}`)
  }
})
