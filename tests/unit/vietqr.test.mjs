// Trang khách: nội dung mã VietQR và lịch tự hỏi trạng thái.
import test from 'node:test'
import assert from 'node:assert/strict'
import { nextTransferCheck, parseTransfer, transferTime, withTimeout } from '../../yshop-drink-uniapp-vue3/pages/table-menu/vietqr.mjs'

const now = Date.UTC(2026, 11, 28, 2)
const data = { orderCode: '123456789012345', amount: '60000', currency: 'VND', qrCode: '000201', checkoutUrl: 'https://pay.payos.vn/web/abc', status: 'PENDING', simulated: false, expiresAt: now + 900_000 }

test('Chỉ hiện mã đúng số tiền của đơn và đường dẫn của payOS', () => {
  assert.deepEqual(parseTransfer(data, 60000, now), { reference: '123456789012345', amount: 60000, simulated: false, qrText: '000201', checkoutUrl: data.checkoutUrl, expiresAt: now + 900_000 })
  for (const change of [{ amount: '60001' }, { currency: 'USD' }, { status: 'PAID' }, { simulated: undefined }, { orderCode: 'x' }]) assert.equal(parseTransfer({ ...data, ...change }, 60000, now), null)
  for (const checkoutUrl of ['http://pay.payos.vn/x', 'https://pay.payos.vn.evil.test/x', 'https://a:b@pay.payos.vn/x', 'javascript:alert(1)', null]) assert.equal(parseTransfer({ ...data, checkoutUrl }, 60000, now).checkoutUrl, '')
  assert.equal(parseTransfer({ ...data, qrCode: '', checkoutUrl: '' }, 60000, now), null)
  assert.equal(parseTransfer({ ...data, qrCode: 'x'.repeat(2000) }, 60000, now).qrText, '')
  assert.deepEqual(parseTransfer({ ...data, simulated: true, checkoutUrl: null }, 60000, now).qrText, '', 'mã mô phỏng không bao giờ thành ảnh QR')
})

test('Hỏi nhanh phút đầu, thưa dần, rồi dừng đúng lúc mã hết hạn', () => {
  const transfer = parseTransfer(data, 60000, now); const at = seconds => nextTransferCheck(transfer, now, now + seconds * 1000)
  assert.deepEqual([at(0), at(59), at(61), at(890), at(900)], [6000, 6000, 20000, 10000, null])
  assert.equal(nextTransferCheck({ ...transfer, simulated: true }, now, now), null); assert.equal(nextTransferCheck(null, now, now), null)
  assert.equal(transferTime(now), '09:00')
})

test('Yêu cầu bị treo thì báo lỗi sau thời hạn để lượt sau vẫn chạy', async () => {
  await assert.rejects(withTimeout(new Promise(() => undefined), 20), /timeout/)
  assert.equal(await withTimeout(Promise.resolve(7), 20), 7)
})
