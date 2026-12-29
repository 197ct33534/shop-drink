// Phiếu tính tiền giấy cuộn: đủ nội dung, phân biệt loại phiếu, không để dữ liệu chèn mã vào trang in.
import test from 'node:test'
import assert from 'node:assert/strict'
import { renderOrderSlip, renderTableSlip, slipHeading } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/slip/orderSlip.mjs'

const slip = (change = {}) => ({ id: 1, orderId: 'abc123', numberId: 45, kind: 'PAID', earlierPrints: 0, printedAt: Date.UTC(2026, 11, 28, 3, 5), shopName: 'Tiệm Trà',
  shopAddress: '12 Lê Lợi', shopPhone: '0901234567', place: 'Bàn 01', createTime: Date.UTC(2026, 11, 27, 17, 0),
  items: [{ name: 'Trà đào', options: ['L', '50% đường'], note: 'Ít đá', quantity: 2, unitPrice: '44000', lineTotal: '88000' }],
  subtotal: '88000', discount: '0', total: '88000', paymentStatus: 'PAID', paymentMethod: 'cash', paidAt: Date.UTC(2026, 11, 28, 3, 0), tendered: '100000', change: '12000', cashier: 'Hà', ...change })
const text = (value, paper = 80) => renderOrderSlip(value, paper).replace(/<style>.*?<\/style>/s, '').replace(/<[^>]+>/g, '|').replace(/\s*\|[\s|]*/g, '|')

test('Phiếu đã thu có đủ thông tin và giờ Việt Nam', () => {
  const content = text(slip())
  for (const part of ['Tiệm Trà', '12 Lê Lợi', 'PHIẾU TÍNH TIỀN', '#45', 'Bàn 01', 'ĐÃ THANH TOÁN', 'Giờ đặt|28/12/2026 00:00', 'Giờ thu|28/12/2026 10:00', 'Trà đào', 'L · 50% đường', 'Ghi chú: Ít đá',
    '2 x 44.000|88.000', 'Tổng cộng|88.000 ₫', 'Phương thức|Tiền mặt', 'Khách đưa|100.000', 'Tiền thối|12.000', 'abc123', 'không phải hóa đơn điện tử']) assert.ok(content.includes(part), part + '\n' + content)
  assert.doesNotMatch(content, /BẢN IN LẠI|Giảm giá|undefined|null/)
})

test('Phân biệt tạm tính, bản in lại và đơn đã hủy', () => {
  const draft = text(slip({ kind: 'PROVISIONAL', paymentStatus: 'UNPAID', paymentMethod: null, paidAt: null, tendered: null, change: null, cashier: null }))
  assert.match(draft, /PHIẾU TẠM TÍNH.*CHƯA THANH TOÁN.*Phải trả\|88\.000/); assert.doesNotMatch(draft, /Phương thức|Khách đưa|Giờ thu/)
  assert.match(text(slip({ earlierPrints: 2 })), /BẢN IN LẠI · lần 3/)
  for (const [paymentStatus, status] of [['REFUNDED', 'ĐÃ HOÀN TIỀN'], ['REFUND_REVIEW', 'CHỜ HOÀN TIỀN'], ['UNPAID', 'CHƯA THU TIỀN']]) {
    assert.deepEqual(slipHeading(slip({ kind: 'CANCELED', paymentStatus })), { title: 'ĐƠN ĐÃ HỦY', status })
  }
  assert.match(text(slip({ discount: '8000', total: '80000' })), /Tiền món\|88\.000\|Giảm giá\|-8\.000/)
})

test('Hai khổ giấy dùng bề rộng in được, chữ của khách không thành mã HTML', () => {
  assert.match(renderOrderSlip(slip(), 58), /width: 48mm/); assert.match(renderOrderSlip(slip(), 80), /width: 72mm/)
  const html = renderOrderSlip(slip({ shopName: '<img src=x>', items: [{ name: '<b>', options: ['"'], note: '<script>', quantity: 1, unitPrice: '0', lineTotal: '0' }] }), 58)
  assert.doesNotMatch(html, /<img|<script|<b>/)
})

test('Phiếu của một khách chỉ ghi phần khách đó trả', () => {
  const guest = text(slip({ paymentSeq: 2, subtotal: '44000', discount: '4000', total: '40000', tendered: '50000', change: '10000' }))
  for (const part of ['#45', 'Bàn 01', 'Phần của một khách · lần thu 2', 'ĐÃ THANH TOÁN', 'Giảm giá|-4.000', 'Khách này trả|40.000 ₫', 'Khách đưa|50.000', 'Tiền thối|10.000', 'Mã đơn abc123']) assert.ok(guest.includes(part), part + '\n' + guest)
  assert.doesNotMatch(guest, /Tổng cộng|undefined|null/)
  assert.match(text(slip({ paymentSeq: 1, items: [] })), /Khách trả theo số tiền, không theo món/)
  assert.doesNotMatch(text(slip()), /Phần của một khách/)
})

const part = (numberId, change = {}) => ({ id: numberId, orderId: 'ma' + numberId, numberId, createTime: Date.UTC(2026, 11, 28, 3, 0), items: slip().items, subtotal: '88000', discount: '0', total: '88000', collected: '88000', remaining: '0', ...change })
const group = (change = {}) => ({ place: 'Bàn 01', settled: true, earlierPrints: 0, printedAt: Date.UTC(2026, 11, 28, 3, 5), shopName: 'Tiệm Trà', shopAddress: null, shopPhone: null, orders: [part(45), part(46)],
  subtotal: '176000', discount: '0', total: '176000', collected: '176000', remaining: '0',
  receipts: [{ paymentMethod: 'cash', amount: '176000', tendered: '200000', change: '24000', cashier: 'Hà', paidAt: 0, numbers: [45, 46] }], ...change })
const tableText = value => renderTableSlip(value, 80).replace(/<style>.*?<\/style>/s, '').replace(/<[^>]+>/g, '|').replace(/\s*\|[\s|]*/g, '|')

test('Phiếu cả bàn giữ số và mã của từng đơn, cộng đúng một tổng', () => {
  const content = tableText(group())
  for (const item of ['PHIẾU TÍNH TIỀN', 'Bàn 01', 'Gộp 2 đơn', 'ĐÃ THANH TOÁN', 'Đơn #45|28/12/2026 10:00', 'Mã đơn ma45', 'Cộng đơn #46|88.000', 'Mã đơn ma46', 'Tổng 2 đơn|176.000 ₫', 'Tiền mặt · #45, #46|176.000', 'Khách đưa 200.000, thối 24.000', 'Thu ngân|Hà']) assert.ok(content.includes(item), item + '\n' + content)
  assert.doesNotMatch(content, /Còn phải trả|Đã thu\||BẢN IN LẠI|undefined|null/)
  assert.match(tableText(group({ earlierPrints: 1 })), /BẢN IN LẠI · lần 2/)
  const single = tableText(group({ orders: [part(45, { discount: '8000', total: '80000' })], subtotal: '88000', discount: '8000', total: '80000' }))
  assert.match(single, /Đơn #45.*Tổng cộng\|80\.000 ₫/); assert.doesNotMatch(single, /Gộp|Tổng 1 đơn|Cộng đơn/); assert.equal(single.match(/Giảm giá/g).length, 1)
})

test('Phiếu cả bàn chưa thu hoặc mới thu một phần thì ghi số còn phải trả', () => {
  const none = tableText(group({ settled: false, collected: '0', remaining: '176000', receipts: [] }))
  assert.match(none, /PHIẾU TẠM TÍNH.*CHƯA THANH TOÁN.*Còn phải trả\|176\.000 ₫/); assert.doesNotMatch(none, /Đã thu\|/)
  const some = tableText(group({ settled: false, collected: '88000', remaining: '88000', receipts: [{ paymentMethod: 'bank_transfer', amount: '88000', tendered: null, change: null, cashier: null, paidAt: 0, numbers: [45] }] }))
  assert.match(some, /ĐÃ THU MỘT PHẦN.*Chuyển khoản · #45\|88\.000.*Đã thu\|88\.000.*Còn phải trả\|88\.000 ₫/); assert.doesNotMatch(some, /Khách đưa|Thu ngân/)
  const refunded = tableText(group({ refunded: '44000', orders: [part(45, { refunded: '44000', refunds: [{ paymentMethod: 'cash', amount: '44000', items: [{ name: 'Trà đào', quantity: 1 }] }] }), part(46)] }))
  assert.match(refunded, /Đã hoàn · Tiền mặt\|-44\.000\|1 x Trà đào.*Đã hoàn\|-44\.000\|Còn lại sau khi hoàn\|132\.000 ₫/)
  assert.doesNotMatch(renderTableSlip(group({ place: '<img src=x>' }), 58), /<img/)
})
