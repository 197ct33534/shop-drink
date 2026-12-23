// Danh sách và xuất Excel đơn hàng trên Admin phải dùng chung bộ lọc.
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { inflateRawSync } from 'node:zlib'
import { BASE, admin, staff, product, tableOrder, sql, uid } from './lib.mjs'

/** Đọc toàn bộ chữ trong tệp xlsx (zip) mà không cần thư viện ngoài. */
function xlsxText(buffer) {
  let text = ''
  for (let at = buffer.lastIndexOf('PK\x05\x06', undefined, 'latin1'), n = buffer.readUInt16LE(at + 10), p = buffer.readUInt32LE(at + 16); n--;) {
    const size = buffer.readUInt32LE(p + 20); const nameLength = buffer.readUInt16LE(p + 28)
    const name = buffer.toString('utf8', p + 46, p + 46 + nameLength); const local = buffer.readUInt32LE(p + 42)
    if (/sharedStrings|sheet1/.test(name)) {
      const start = local + 30 + buffer.readUInt16LE(local + 26) + buffer.readUInt16LE(local + 28)
      const data = buffer.subarray(start, start + size)
      text += (buffer.readUInt16LE(p + 10) ? inflateRawSync(data) : data).toString('utf8')
    }
    p += 46 + nameLength + buffer.readUInt16LE(p + 30) + buffer.readUInt16LE(p + 32)
  }
  return text
}
const exportOrders = async (token, query) => {
  const response = await fetch(`${BASE}/admin-api/order/store-order/export-excel?${new URLSearchParams(query)}`, { headers: { Authorization: 'Bearer ' + token } })
  const buffer = Buffer.from(await response.arrayBuffer())
  assert.equal(buffer.toString('latin1', 0, 2), 'PK', 'phải là tệp Excel xlsx: ' + buffer.toString('utf8', 0, 200))
  return { text: xlsxText(buffer), headers: response.headers }
}

const token = await staff('admin'); const name = 'Khách xuất ' + uid().slice(0, 8)
const item = product({ price: 35000 }); const orders = {}
for (const [key, change] of Object.entries({
  unpaid: 'paid=0', cash: "paid=1,pay_type='cash',status=0", done: "paid=1,pay_type='cash',status=3", refunded: "paid=1,pay_type='vietqr_simulated',refund_status=2",
  transfer: "paid=1,pay_type='bank_transfer',status=3" })) {
  const created = await tableOrder({ items: [{ item }] }); assert.equal(created.code, 0, created.msg)
  sql(`UPDATE yshop_store_order SET ${change},real_name='${name}' WHERE id=${created.id}`); orders[key] = created.orderId
}
const cases = [
  ['Tất cả', {}, ['unpaid', 'cash', 'done', 'refunded', 'transfer']],
  ['Chưa thanh toán', { orderStatus: 0 }, ['unpaid']],
  ['Đang pha chế', { orderStatus: 1 }, ['cash']],
  ['Đã nhận món', { orderStatus: 4 }, ['done', 'transfer']],
  ['Đơn hoàn tiền', { orderStatus: 5 }, ['refunded']],
  ['Tiền mặt', { payStatus: 'cash' }, ['unpaid', 'cash', 'done']],
  ['VietQR', { payStatus: 'vietqr_simulated' }, ['refunded']],
  ['Chuyển khoản', { payStatus: 'bank_transfer' }, ['transfer']],
  ['Giao hàng', { orderType: 'takeout' }, []],
]
for (const [label, filter, expected] of cases) test(`Lọc "${label}": danh sách và Excel khớp nhau`, async () => {
  const query = { realName: name, orderStatus: '', payStatus: '', orderType: '', ...filter }
  const page = await admin('GET', '/order/store-order/page?' + new URLSearchParams({ pageNo: 1, pageSize: 50, ...query }), { token })
  assert.equal(page.code, 0, page.msg)
  const wanted = expected.map(key => orders[key]).sort()
  assert.deepEqual(page.data.list.map(row => row.orderId).sort(), wanted)
  const { text } = await exportOrders(token, query)
  assert.deepEqual(Object.values(orders).filter(id => text.includes(id)).sort(), wanted)
})

test('Excel ghi phương thức thanh toán bằng tiếng Việt, tách chuyển khoản khỏi tiền mặt', async () => {
  const methods = async payStatus => {
    const { text } = await exportOrders(token, { realName: name, payStatus })
    return ['Tiền mặt', 'Chuyển khoản', 'VietQR (mô phỏng)', 'bank_transfer', 'vietqr_simulated'].filter(label => text.includes(label))
  }
  assert.deepEqual(await methods('cash'), ['Tiền mặt'])
  assert.deepEqual(await methods('bank_transfer'), ['Chuyển khoản'])
  assert.deepEqual(await methods('vietqr_simulated'), ['VietQR (mô phỏng)'])
})

test('Tệp Excel có đuôi xlsx đúng định dạng và tiêu đề tiếng Việt', async () => {
  const { text, headers } = await exportOrders(token, { realName: name })
  assert.match(decodeURIComponent(headers.get('content-disposition') ?? ''), /\.xlsx/)
  assert.match(text, /Mã đơn hàng/); assert.doesNotMatch(text, /[\u4e00-\u9fff]/)
})

test('Ảnh tải lên mở được từ mọi máy, không trỏ về localhost của máy lập trình', async () => {
  const bytes = Buffer.from('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR4nGNgYPgPAAEDAQAIicLsAAAAAElFTkSuQmCC', 'base64')
  const form = new FormData(); form.append('file', new Blob([bytes], { type: 'image/png' }), `PCL1223-${uid()}.png`)
  const response = await fetch(BASE + '/admin-api/infra/file/upload', { method: 'POST', headers: { Authorization: 'Bearer ' + token }, body: form })
  const { code, data, msg } = await response.json()
  assert.equal(code, 0, msg); assert.match(data, /^\/admin-api\/infra\/file\/\d+\/get\//)
  const image = await fetch(BASE + data)
  assert.deepEqual(Buffer.from(await image.arrayBuffer()), bytes)
})
