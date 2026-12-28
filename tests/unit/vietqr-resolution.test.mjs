// Xử lý khoản VietQR không khớp: chia tiền cho đơn, cách chọn sẵn và câu tóm tắt.
import test from 'node:test'
import assert from 'node:assert/strict'
import { allocate, describeHandled, suggestedAction } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/vietqr/resolution.mjs'

test('Tính vào đơn tối đa số còn phải thu, phần dư trả lại khách', () => {
  assert.deepEqual(allocate('20000', '35000'), { applied: '20000', excess: '0', remaining: '15000' })
  assert.deepEqual(allocate('50000', '35000'), { applied: '35000', excess: '15000', remaining: '0' })
  assert.deepEqual(allocate('35000', '35000'), { applied: '35000', excess: '0', remaining: '0' })
  assert.deepEqual(allocate('35000', null), { applied: '0', excess: '35000', remaining: '0' })
})

test('Chọn sẵn theo tình trạng của đơn', () => {
  assert.equal(suggestedAction({ due: null, recordedByHand: '35000' }), undefined, 'không đoán khách chuyển một hay hai lần')
  assert.equal(suggestedAction({ due: '15000', recordedByHand: null }), 'APPLY')
  assert.equal(suggestedAction({ due: null, recordedByHand: null }), 'RETURNED')
})

test('Câu tóm tắt nói rõ tiền đã đi đâu', () => {
  const handled = change => describeHandled({ action: 'APPLY', orderNumber: 12, applied: '35000', returned: '0', returnMethod: null, ...change }, amount => amount + 'đ')
  assert.equal(handled({}), 'Tính 35000đ vào đơn #12')
  assert.equal(handled({ returned: '5000', returnMethod: 'cash' }), 'Tính 35000đ vào đơn #12, trả lại khách 5000đ bằng tiền mặt')
  assert.equal(handled({ action: 'RETURNED', returned: '35000', returnMethod: 'bank_transfer' }), 'Đã trả lại khách 35000đ bằng chuyển khoản')
  assert.equal(handled({ action: 'RECORDED' }), 'Là 35000đ đã ghi tay ở đơn #12')
  assert.match(handled({ action: 'NOTE' }), /chưa có chỗ trong sổ/)
})
