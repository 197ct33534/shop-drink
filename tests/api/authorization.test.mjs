// Phân quyền và cách ly chi nhánh. Lỗi nghiệp vụ trả HTTP 200 kèm mã trong thân JSON.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { admin, app, staff, product, member, memberToken, sql, one, num, uid, SHOP } from './lib.mjs'

const FORBIDDEN = 403
const UNAUTHORIZED = 401
const OTHER = Number(one(`SELECT id FROM yshop_store_shop WHERE id<>${SHOP} AND deleted=0 ORDER BY id DESC LIMIT 1`))

/** Phiên quản lý cửa hàng (vai trò "common") gắn với chi nhánh mẫu. */
function manager() {
  const name = 'qa' + uid().slice(0, 12); const token = uid()
  sql(`INSERT INTO system_users (username,password,nickname,status) VALUES ('${name}','x','Quản lý test',0);
    INSERT INTO system_user_role (user_id,role_id) SELECT id,2 FROM system_users WHERE username='${name}';
    INSERT INTO system_oauth2_access_token (user_id,user_type,user_info,access_token,refresh_token,client_id,scopes,expires_time,shop_id)
    SELECT id,2,'{}','${token}','${uid()}','default',NULL,DATE_ADD(NOW(), INTERVAL 1 DAY),${SHOP} FROM system_users WHERE username='${name}'`)
  return token
}
const blocked = (result, label) => assert.ok([FORBIDDEN, UNAUTHORIZED].includes(result.code), `${label}: ${result.code} ${result.msg}`)

test('Thu ngân và pha chế không gọi được chức năng ngoài quyền', async t => {
  const item = product()
  for (const username of ['vncashier', 'vnbarista']) {
    const token = await staff(username)
    for (const [method, path, body] of [
      ['GET', `/product/store-product/sale?id=${item.id}&type=1`], ['GET', `/product/store-product/info/${item.id}`],
      ['POST', '/product/store-product/isFormatAttr/0', { attrs: [] }],
      ['GET', '/shop/material/page?pageNo=1&pageSize=10'], ['DELETE', '/shop/material/delete?id=0'], ['DELETE', '/shop/material-group/delete?id=0'],
      ['GET', '/order/express/set'], ['POST', '/order/express/set', { apiKey: 'x' }],
      ['GET', '/coupon/user/page?pageNo=1&pageSize=10'], ['GET', '/order/store-order/count'],
    ]) await t.test(`${username} ${method} ${path.split('?')[0].replace(/\d{5,}/, '{id}')}`, async () =>
      blocked(await admin(method, path, { token, body }), path))
  }
  assert.equal(num(`SELECT is_show FROM yshop_store_product WHERE id=${item.id}`), 1, 'món không bị tắt bán')
})

test('Khách chưa đăng nhập không tải tệp hay liên kết mạng xã hội được', async () => {
  const form = new FormData(); form.append('file', new Blob(['x'], { type: 'text/plain' }), 'x.txt')
  const upload = await (await fetch((process.env.YSHOP_TEST_BASE ?? 'http://127.0.0.1:48150') + '/app-api/infra/file/upload', { method: 'POST', body: form })).json()
  blocked(upload, 'upload')
  blocked(await app('POST', '/system/social-user/bind', { body: { type: 34, code: 'x', state: 'x' } }), 'bind')
  blocked(await app('DELETE', '/system/social-user/unbind', { body: { type: 34, openid: 'x' } }), 'unbind')
})

test('Token khách thành viên không dùng được cho API quản trị', async () => {
  const token = memberToken(member())
  blocked(await admin('GET', '/order/store-order/page?pageNo=1&pageSize=1', { token }), 'admin api')
})

test('Admin tổng vẫn dùng được các chức năng vừa thêm quyền', async () => {
  const token = await staff('admin'); const item = product()
  for (const path of ['/shop/material/page?pageNo=1&pageSize=1', '/shop/material-group/page?pageNo=1&pageSize=1', '/coupon/user/page?pageNo=1&pageSize=1',
    '/order/store-order/count', '/order/store-order/notice', '/product/store-product/info/0'])
    assert.equal((await admin('GET', path, { token })).code, 0, path)
  assert.equal((await admin('GET', `/product/store-product/sale?id=${item.id}&type=1`, { token })).code, 0)
  assert.equal(num(`SELECT is_show FROM yshop_store_product WHERE id=${item.id}`), 0)
})

test('Quản lý chi nhánh chỉ sửa được món của chi nhánh mình', async () => {
  const token = manager(); const own = product(); const other = product({ shop: OTHER })
  assert.equal((await admin('GET', `/product/store-product/sale?id=${own.id}&type=1`, { token })).code, 0)
  for (const [method, path] of [['GET', `/product/store-product/sale?id=${other.id}&type=1`], ['GET', `/product/store-product/get?id=${other.id}`],
    ['GET', `/product/store-product/info/${other.id}`], ['GET', `/product/store-product/list?ids=${other.id}`], ['DELETE', `/product/store-product/delete?id=${other.id}`]])
    assert.equal((await admin(method, path, { token })).code, FORBIDDEN, path)
  assert.equal(one(`SELECT CONCAT(is_show+0,deleted+0) FROM yshop_store_product WHERE id=${other.id}`), '10')
})

test('Quản lý chi nhánh không sửa voucher, danh mục, thông tin của chi nhánh khác', async () => {
  const token = manager(); const code = uid()
  sql(`INSERT INTO yshop_coupon (shop_id,title,is_switch,least,value,start_time,end_time,create_time,update_time,exchange_code,receive,distribute,instructions)
    VALUES ('${OTHER}','Voucher chi nhánh khác',1,0,1000,NOW(),DATE_ADD(NOW(),INTERVAL 1 DAY),NOW(),NOW(),'${code}',0,1,'');
    INSERT INTO yshop_store_product_category (shop_id,shop_name,parent_id,name,pic_url,sort,status) VALUES (${OTHER},'',0,'${code}','',0,0)`)
  const coupon = one(`SELECT id FROM yshop_coupon WHERE exchange_code='${code}'`); const category = one(`SELECT id FROM yshop_store_product_category WHERE name='${code}'`)
  const paths = [['DELETE', `/coupon//delete?id=${coupon}`], ['GET', `/coupon//get?id=${coupon}`],
    ['DELETE', `/product/category/delete?id=${category}`], ['GET', `/store/shop/get?id=${OTHER}`]]
  for (const [method, path] of paths) assert.equal((await admin(method, path.replace('//', '/'), { token })).code, FORBIDDEN, path)
  assert.equal(num(`SELECT deleted+0 FROM yshop_coupon WHERE id=${coupon}`), 0)
})

test('Số điện thoại nhân viên theo chuẩn Việt Nam', async () => {
  const token = await staff('admin')
  const save = mobile => admin('POST', '/system/user/create', { token,
    body: { username: 'qa' + uid().slice(0, 12), nickname: 'Nhân viên', password: 'Test1234', mobile, email: '', sex: 0, postIds: [], remark: '' } })
  const good = '03' + String(10_000_000 + Math.floor(Math.random() * 89_999_999))
  const created = await save(good)
  assert.equal(created.code, 0, created.msg)
  for (const mobile of ['13800138000', '0123456789', '09123', '091234567a', '+84912345678']) {
    const result = await save(mobile)
    assert.equal(result.code, 400, mobile); assert.match(result.msg, /Số điện thoại không hợp lệ/)
  }
})

test('Đổi tên không đổi được số điện thoại đăng nhập', async () => {
  const user = member(); const token = memberToken(user)
  const result = await app('POST', '/member/user/update-nickname', { token,
    body: { nickname: 'Tên mới', birthday: '2000-01-01', avatar: 'x', gender: 1, mobile: '0999999999' } })
  assert.equal(result.code, 0, result.msg)
  assert.equal(one(`SELECT CONCAT(nickname,'|',mobile) FROM yshop_user WHERE id=${user.id}`), 'Tên mới|' + user.mobile)
})

test('Trạng thái mở cửa lấy theo lựa chọn của quán, không phụ thuộc giờ bấm Lưu', async () => {
  const token = await staff('admin'); const shop = (await admin('GET', `/store/shop/get?id=${OTHER}`, { token })).data
  const now = Date.now(); const past = new Date(now - 3 * 3600_000).getTime()
  const original = sql(`SELECT start_time,end_time,status+0,admin_id FROM yshop_store_shop WHERE id=${OTHER}`)[0]
  try {
    const saved = await admin('PUT', '/store/shop/update', { token, body: { ...shop, adminId: ['999999'], status: 1, startTime: past, endTime: past + 60_000 } })
    assert.equal(saved.code, 0, saved.msg)
    assert.equal(num(`SELECT status+0 FROM yshop_store_shop WHERE id=${OTHER}`), 1)
  } finally {
    sql(`UPDATE yshop_store_shop SET start_time='${original[0]}',end_time='${original[1]}',status=${original[2]},admin_id='${original[3]}' WHERE id=${OTHER}`)
  }
})

test('Khoảng cách tới quán tính đúng ở Việt Nam', async () => {
  const shop = sql(`SELECT lat,lng,name FROM yshop_store_shop WHERE id=${SHOP}`)[0]
  // 0,1 độ kinh tuyến tại vĩ độ Sài Gòn dài khoảng 10,9 km (ở vĩ độ Bắc Kinh chỉ khoảng 9,8 km).
  const result = await app('GET', `/store/list?lat=${shop[0]}&lng=${Number(shop[1]) + 0.1}&shop_id=${SHOP}&kw=`)
  assert.equal(result.code, 0, result.msg)
  const expected = 6378138 * 0.1 * Math.PI / 180 * Math.cos(Number(shop[0]) * Math.PI / 180)
  const meters = Number(result.data.find(item => Number(item.id) === SHOP).dis)
  assert.ok(Math.abs(meters - expected) < expected * 0.01, `${meters} m, cần khoảng ${expected} m`)
})

test('Đăng nhập bằng OTP: mã sai và mã đã dùng bị từ chối, số nước ngoài không gửi được', async t => {
  if (num("SELECT COUNT(*) FROM system_sms_channel WHERE status=0 AND code='DEBUG_DING_TALK' AND deleted=0")) return t.skip('Kênh SMS mẫu đang bật, không gửi số điện thoại ra ngoài')
  const mobile = '09' + String(Date.now()).slice(-8)
  const send = number => app('POST', '/member/auth/send-sms-code', { body: { mobile: number, scene: 1 } })
  const login = code => app('POST', '/member/auth/sms-login', { body: { mobile, code, from: 'h5' } })
  assert.notEqual((await send('13800138000')).code, 0)
  const sent = await send(mobile); assert.equal(sent.code, 0, sent.msg)
  assert.notEqual((await send(mobile)).code, 0, 'không cho gửi lại ngay')
  const code = one(`SELECT code FROM system_sms_code WHERE mobile='${mobile}' ORDER BY id DESC LIMIT 1`)
  assert.notEqual((await login(code === '1234' ? '4321' : '1234')).code, 0)
  const first = await login(code); assert.equal(first.code, 0, first.msg); assert.ok(first.data.accessToken)
  assert.notEqual((await login(code)).code, 0, 'mã chỉ dùng một lần')
})
