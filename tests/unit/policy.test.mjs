// Chính sách của quán: nội dung khách nhận, mẫu soạn sẵn cho chủ quán và câu nhắc phần còn thiếu.
import test from 'node:test'
import assert from 'node:assert/strict'
import { parsePolicy, policyId, policyRejection } from '../../yshop-drink-uniapp-vue3/pages/table-menu/policy.mjs'
import { orderRejection } from '../../yshop-drink-uniapp-vue3/pages/table-menu/cart.mjs'
import { draftPolicy, missingPolicyPart, TERMS } from '../../yshop-drink-vue3/src/views/mall/store/shop/policy.mjs'

const shop = { shopId: 1, current: null, shopName: 'Tiệm Trà', shopAddress: '1 Lê Lợi', shopPhone: '0900 000 000' }
const filled = () => Object.fromEntries(Object.entries(draftPolicy(shop)).map(([key, value]) => [key, value.replace(/\[điền[^\]]*\]/g, '7')]))

test('Mẫu điền sẵn tên quán và chặn công bố khi còn chỗ trống', () => {
  const draft = draftPolicy(shop)
  assert.deepEqual([draft.sellerName, draft.sellerAddress, draft.phone], ['Tiệm Trà', '1 Lê Lợi', '0900 000 000'])
  assert.match(missingPolicyPart(draft), /Còn chỗ \[điền/)
  assert.equal(missingPolicyPart(filled()), '')
  assert.match(missingPolicyPart({ ...filled(), phone: ' ' }), /số điện thoại/)
  assert.match(missingPolicyPart({ ...filled(), refundTerms: '' }), /Hủy đơn và hoàn tiền/)
  assert.ok(TERMS.every(({ key }) => draft[key].length < 4000), 'mẫu phải vừa giới hạn của máy chủ')
})

test('Đã công bố thì mở lại đúng bản đang áp dụng, không trộn với mẫu', () => {
  const content = { ...filled(), refundTerms: 'Quán tự viết' }
  assert.deepEqual(draftPolicy({ ...shop, current: { revision: 2, content } }), content)
})

test('Trang khách chỉ hiện bản đúng mã và đủ phần bắt buộc', () => {
  const value = { id: 9, revision: 1, content: filled(), publishedAt: Date.UTC(2026, 11, 28, 18) }
  const policy = parsePolicy(value, 9)
  assert.deepEqual([policy.seller, policy.phoneLink, policy.publishedOn, policy.sections.length], ['Tiệm Trà', 'tel:0900000000', '29/12/2026', 5])
  assert.equal(parsePolicy(value, 8), null)
  assert.equal(parsePolicy({ ...value, content: { ...value.content, privacyTerms: ' ' } }, 9), null)
  assert.deepEqual([undefined, null, 0, 'x', '12'].map(policyId), [null, null, null, null, 12])
})

test('Bị từ chối vì chính sách đổi thì chắc chắn chưa có đơn, kể cả khi gửi lại', () => {
  const failure = { data: { code: 1009000111, msg: 'x' } }
  assert.ok(policyRejection(failure)); assert.ok(!policyRejection({ data: { code: 409 } }))
  assert.match(orderRejection(failure, true), /Chính sách của quán vừa cập nhật/)
})
