// Thư viện dùng chung cho test API. Chỉ chạy trên backend và schema kiểm thử riêng.
import { execFileSync } from 'node:child_process'
import { createHmac, randomBytes } from 'node:crypto'

const env = (name, fallback) => process.env[name] ?? fallback
export const BASE = env('YSHOP_TEST_BASE', 'http://127.0.0.1:48150')
export const SHOP = 91001
const SCHEMA = env('YSHOP_TEST_SCHEMA', '')
const CHECKSUM_KEY = env('YSHOP_TEST_VIETQR_KEY', '')

// Bộ test tạo và xóa dữ liệu, vì vậy từ chối chạy nếu tên schema không phải schema test.
if (!/test/i.test(SCHEMA)) {
  throw new Error('Đặt YSHOP_TEST_SCHEMA là schema kiểm thử riêng (tên phải có chữ "test").')
}

/** Chạy SQL trên schema kiểm thử, trả về mảng dòng, mỗi dòng là mảng cột dạng chuỗi. */
export function sql(query) {
  const output = execFileSync(env('YSHOP_TEST_MYSQL', 'mysql'), [
    '-h' + env('YSHOP_TEST_DB_HOST', '127.0.0.1'), '-P' + env('YSHOP_TEST_DB_PORT', '3306'),
    '-u' + env('YSHOP_TEST_DB_USER', 'root'), '--default-character-set=utf8mb4', '-N', '-B', SCHEMA,
  ], { input: query, encoding: 'utf8', env: { ...process.env, MYSQL_PWD: env('YSHOP_TEST_DB_PASSWORD', '') },
    stdio: ['pipe', 'pipe', 'pipe'] })
  return output.split(/\r?\n/).filter(Boolean).map(row => row.split('\t'))
}
export const one = query => sql(query)[0]?.[0]
export const num = query => Number(one(query))
export const uid = () => randomBytes(16).toString('hex')

/** Gọi API. Trả về { http, code, msg, data }. */
export async function call(method, path, { token, body, headers, raw } = {}) {
  const response = await fetch(BASE + path, {
    method,
    headers: { ...(body != null || raw ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: 'Bearer ' + token } : {}), ...headers },
    body: raw ?? (body != null ? JSON.stringify(body) : undefined),
    signal: AbortSignal.timeout(20_000),
  })
  const text = await response.text()
  let json = {}
  try { json = JSON.parse(text) } catch { /* giữ nguyên văn bản cho tệp nhị phân */ }
  return { http: response.status, code: json.code, msg: json.msg, data: json.data, text }
}
export const admin = (method, path, options) => call(method, '/admin-api' + path, options)
export const app = (method, path, options) => call(method, '/app-api' + path, options)

const tokens = new Map()
/** Tài khoản mẫu: admin, vncashier, vnbarista. Mật khẩu mẫu được đặt trong fixture. */
export async function staff(username) {
  if (!tokens.has(username)) {
    const result = await admin('POST', '/system/auth/login', {
      body: { username, password: env('YSHOP_TEST_STAFF_PASSWORD', 'YshopVnLocal2026') } })
    if (result.code !== 0) throw new Error(`Không đăng nhập được ${username}: ${result.msg}`)
    tokens.set(username, result.data.accessToken)
  }
  return tokens.get(username)
}

let sequence = Date.now() % 1_000_000_000
/** Món riêng cho từng test để các tệp chạy song song không tranh tồn kho. */
export function product({ price = 30000, stock = 50, skus, shop = SHOP, show = 1, name } = {}) {
  const id = 1_000_000_000 + (sequence++ % 900_000_000) + Math.floor(Math.random() * 1000) * 1000
  const variants = skus ?? [{ sku: 'M', price, stock }]
  const total = variants.reduce((sum, item) => sum + item.stock, 0)
  const title = name ?? 'Món test ' + id
  sql(`INSERT INTO yshop_store_product (id,shop_id,shop_name,image,slider_image,store_name,store_info,keyword,cate_id,
      price,stock,sales,is_show,spec_type,give_integral,description)
    VALUES (${id},${shop},'','','','${title}','','','${shop}',${variants[0].price},${total},0,${show},1,0,'');
    INSERT INTO yshop_store_product_attr_value (product_id,sku,stock,sales,price,\`unique\`,cost)
    VALUES ${variants.map(v => `(${id},'${v.sku}',${v.stock},0,${v.price},'${uid()}',0)`).join(',')};`)
  return { id, title, sku: variants[0].sku, price: variants[0].price }
}
export const stockOf = item => ({
  product: num(`SELECT stock FROM yshop_store_product WHERE id=${item.id}`),
  sku: num(`SELECT stock FROM yshop_store_product_attr_value WHERE product_id=${item.id} AND sku='${item.sku}'`),
})

/** Bàn riêng cho từng test. */
export function table(shop = SHOP) {
  const token = randomBytes(32).toString('base64url')
  const label = 'T' + randomBytes(6).toString('hex')
  sql(`INSERT INTO yshop_store_table (shop_id,label,enabled,token) VALUES (${shop},'${label}',b'1','${token}')`)
  return { token, label, id: num(`SELECT id FROM yshop_store_table WHERE token='${token}'`) }
}

/** Đặt một đơn tại bàn và trả về cả id nội bộ. */
export async function tableOrder({ items, total, at = table(), requestId = uid(), voucherCode } = {}) {
  const lines = items.map(({ item, quantity = 1, note }) => ({ productId: item.id, sku: item.sku, quantity, ...(note ? { note } : {}) }))
  const expectedTotal = String(total ?? items.reduce((sum, { item, quantity = 1 }) => sum + item.price * quantity, 0))
  const body = { token: at.token, requestId, expectedTotal, items: lines, ...(voucherCode ? { voucherCode } : {}) }
  const result = await app('POST', '/store/table/orders', { body })
  const id = result.code === 0 ? num(`SELECT id FROM yshop_store_order WHERE order_id='${result.data.orderId}'`) : null
  return { ...result, id, requestId, body, at, orderId: result.data?.orderId, total: expectedTotal }
}

/** Webhook VietQR mô phỏng đã ký HMAC. */
export function vietQrWebhook(event, { signature } = {}) {
  const raw = JSON.stringify(event)
  return app('POST', '/store/table/orders/vietqr/simulated-webhook', { raw,
    headers: { 'X-Shop-Drink-Signature': signature ?? createHmac('sha256', CHECKSUM_KEY).update(raw).digest('hex') } })
}

/** Khách thành viên có mật khẩu mẫu, số điện thoại Việt Nam và số dư cho trước. */
export function member({ money = 0, integral = 0, mobile } = {}) {
  const phone = mobile ?? '09' + String(10_000_000 + Math.floor(Math.random() * 89_999_999))
  sql(`INSERT INTO yshop_user (username,password,nickname,mobile,status,now_money,integral,login_type,create_time)
    SELECT '${phone}', password, 'Khách test', '${phone}', 0, ${money}, ${integral}, 'h5', NOW()
    FROM system_users WHERE username='vncashier'`)
  return { mobile: phone, id: num(`SELECT id FROM yshop_user WHERE mobile='${phone}' ORDER BY id DESC LIMIT 1`) }
}
/** Tạo phiên đăng nhập trực tiếp trong DB để test luồng thành viên độc lập với đăng nhập. */
export function memberToken(user) {
  const token = uid()
  sql(`INSERT INTO system_oauth2_access_token (user_id,user_type,user_info,access_token,refresh_token,client_id,scopes,expires_time,creator,updater)
    VALUES (${user.id},1,'{}','${token}','${uid()}','default',NULL,DATE_ADD(NOW(), INTERVAL 1 DAY),'1','1')`)
  return token
}
