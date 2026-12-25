// Thư viện dùng chung cho test API. Chỉ chạy trên backend và schema kiểm thử riêng.
import { execFileSync } from 'node:child_process'
import { createHmac, randomBytes } from 'node:crypto'
import { inflateRawSync } from 'node:zlib'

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

/** Phiên nhân viên gắn với một chi nhánh. Mặc định là quản lý cửa hàng (vai trò "common", id 2). */
export function manager({ roleId = 2, shop = SHOP } = {}) {
  const name = 'qa' + uid().slice(0, 12); const token = uid()
  sql(`INSERT INTO system_users (username,password,nickname,status) VALUES ('${name}','x','Quản lý test',0);
    INSERT INTO system_user_role (user_id,role_id) SELECT id,${roleId} FROM system_users WHERE username='${name}';
    INSERT INTO system_oauth2_access_token (user_id,user_type,user_info,access_token,refresh_token,client_id,scopes,expires_time,shop_id)
    SELECT id,2,'{}','${token}','${uid()}','default',NULL,DATE_ADD(NOW(), INTERVAL 1 DAY),${shop} FROM system_users WHERE username='${name}'`)
  return token
}

/**
 * Món riêng cho từng test để các tệp chạy song song không tranh tồn kho.
 * Mã món do chính bảng món cấp (AUTO_INCREMENT) nên không trùng giữa các tệp chạy song song, giữa các lần chạy,
 * hay với món lưu qua API. Test cần một chi nhánh riêng thì lấy mã của một món vừa tạo làm mã chi nhánh.
 */
export function product({ price = 30000, stock = 50, skus, shop = SHOP, show = 1, name } = {}) {
  const variants = skus ?? [{ sku: 'M', price, stock }]
  const total = variants.reduce((sum, item) => sum + item.stock, 0)
  const id = num(`START TRANSACTION;
    INSERT INTO yshop_store_product (shop_id,shop_name,image,slider_image,store_name,store_info,keyword,cate_id,
      price,stock,sales,is_show,spec_type,give_integral,description)
    VALUES (${shop},'','','','${name ?? ''}','','','${shop}',${variants[0].price},${total},0,${show},1,0,'');
    SET @id = LAST_INSERT_ID();
    UPDATE yshop_store_product SET store_name=CONCAT('Món test ', @id) WHERE id=@id AND store_name='';
    INSERT INTO yshop_store_product_attr_value (product_id,sku,stock,sales,price,\`unique\`,cost)
    VALUES ${variants.map(v => `(@id,'${v.sku}',${v.stock},0,${v.price},'${uid()}',0)`).join(',')};
    COMMIT;
    SELECT @id`)
  return { id, title: name ?? 'Món test ' + id, sku: variants[0].sku, price: variants[0].price }
}
/** Món không có tùy chọn, lưu qua trang quản trị như chủ quán vẫn làm. */
export async function plainProduct({ price = 25000, stock = 9 } = {}) {
  const title = 'Cà phê đen ' + uid().slice(0, 8)
  const saved = await admin('POST', '/product/store-product/create', { token: await staff('admin'), body: {
    shopId: SHOP, image: '/qa.png', slider_image: ['/qa.png'], store_name: title, cate_id: String(SHOP), keyword: '',
    unit_name: 'ly', store_info: '', description: 'Món không có tùy chọn', ficti: 0, give_integral: 0, sort: 0, is_show: 1,
    price, otPrice: price, stock: 0, is_new: 0, postage: 0, is_postage: 0, is_sub: 0, is_integral: 0, id: 0, spec_type: 0,
    temp_id: '', items: [], attrs: [{ pic: '', price, cost: 0, ot_price: price, stock, bar_code: '', integral: 0 }] } })
  if (saved.code !== 0) throw new Error('Không lưu được món: ' + saved.msg)
  return { id: num(`SELECT id FROM yshop_store_product WHERE store_name='${title}'`), title, sku: '', price }
}
/** Món không có tùy chọn lưu từ trước khi Việt hóa: nhóm và dòng giá giữ chỗ còn mang tên gốc. */
export function legacyPlainProduct({ price = 25000, stock = 9 } = {}) {
  const item = product({ price, stock, skus: [{ sku: '默认', price, stock }] })
  sql(`UPDATE yshop_store_product SET spec_type=0 WHERE id=${item.id};
    INSERT INTO yshop_store_product_attr (product_id,attr_name,attr_values) VALUES (${item.id},'规格','默认')`)
  return { ...item, sku: '' }
}
/** Chữ không được lọt ra màn hình hay giấy in: chữ Hán và tên nhóm giữ chỗ. */
export const PLACEHOLDER_TEXT = /[\u3400-\u9fff]|Quy cách|Mặc định/
/** Dòng giá của món không có tùy chọn: [SKU lưu trong kho, tồn kho, đã bán]. */
export const plainVariant = item => sql(`SELECT sku,stock,sales FROM yshop_store_product_attr_value WHERE product_id=${item.id}`)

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

/** Nội dung XML trong tệp xlsx (zip), đọc không cần thư viện ngoài. */
export function xlsxFiles(buffer) {
  const files = { strings: '', sheet: '', styles: '' }
  for (let at = buffer.lastIndexOf('PK\x05\x06', undefined, 'latin1'), n = buffer.readUInt16LE(at + 10), p = buffer.readUInt32LE(at + 16); n--;) {
    const size = buffer.readUInt32LE(p + 20); const nameLength = buffer.readUInt16LE(p + 28)
    const name = buffer.toString('utf8', p + 46, p + 46 + nameLength); const local = buffer.readUInt32LE(p + 42)
    const key = { 'xl/sharedStrings.xml': 'strings', 'xl/worksheets/sheet1.xml': 'sheet', 'xl/styles.xml': 'styles' }[name]
    if (key) {
      const start = local + 30 + buffer.readUInt16LE(local + 26) + buffer.readUInt16LE(local + 28)
      const data = buffer.subarray(start, start + size)
      files[key] = (buffer.readUInt16LE(p + 10) ? inflateRawSync(data) : data).toString('utf8')
    }
    p += 46 + nameLength + buffer.readUInt16LE(p + 30) + buffer.readUInt16LE(p + 32)
  }
  return files
}
const plain = xml => [...xml.matchAll(/<t[^>]*>([^<]*)<\/t>/g)].map(match => match[1]).join('')
  .replace(/&#(x?)([0-9a-f]+);/gi, (_, hex, code) => String.fromCodePoint(parseInt(code, hex ? 16 : 10)))
  .replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&apos;/g, "'").replace(/&amp;/g, '&')
/** Các dòng của trang đầu dạng { "Tên cột": giá trị }. Ô số và ô ngày giữ kiểu số như Excel lưu. */
export function xlsxRows(buffer) {
  const { strings, sheet } = xlsxFiles(buffer)
  const shared = [...strings.matchAll(/<si>(.*?)<\/si>/gs)].map(match => plain(match[1]))
  const rows = [...sheet.matchAll(/<row [^>]*>(.*?)<\/row>/gs)].map(row => Object.fromEntries(
    [...row[1].matchAll(/<c r="([A-Z]+)\d+"([^>]*?)(?:\/>|>(.*?)<\/c>)/gs)].map(([, column, attributes, body = '']) => {
      const value = body.match(/<v>(.*?)<\/v>/s)?.[1]
      return [column, /t="s"/.test(attributes) ? shared[value] : /t="inlineStr"/.test(attributes) ? plain(body) : value && Number(value)]
    })))
  const head = Object.entries(rows.shift())
  return rows.map(row => Object.fromEntries(head.map(([column, title]) => [title, row[column] ?? ''])))
}
