// Phiếu tính tiền giấy cuộn: đủ nội dung, phân biệt loại phiếu, không để dữ liệu chèn mã vào trang in.
import test from 'node:test'
import assert from 'node:assert/strict'
import { renderOrderSlip, slipHeading } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/slip/orderSlip.mjs'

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
