import test from 'node:test'
import assert from 'node:assert/strict'
import { mergeStoredOrders, orderRejection, quoteFailure, reconcileDelivery, remainingQuantity, repriceCart } from '../../yshop-drink-uniapp-vue3/pages/table-menu/cart.mjs'
import { reconcileQuote, vndAmount } from '../../yshop-drink-uniapp-vue3/pages/table-menu/quote.mjs'
import { getOptionGroups, resolveSelection } from '../../yshop-drink-uniapp-vue3/pages/table-menu/sku.mjs'

const reject = (code, msg) => ({ data: { code, msg } })

test('Món hết hàng, giá đổi, voucher sai: mở lại giỏ hàng cho khách sửa', () => {
  assert.match(orderRejection(reject(1009000102, 'Món Trà đào không đủ số lượng. Hiện còn 1.')), /Trà đào.*sửa giỏ hàng/)
  for (const code of [1009000101, 1009000102, 1009000103, 400, 403, 404, 409]) assert.ok(orderRejection(reject(code)), String(code))
})

test('Chưa rõ kết quả thì giữ yêu cầu cũ để không tạo hai đơn', () => {
  for (const failure of [undefined, new Error('Network'), { status: 0 }, { status: 429 }, reject(500), reject(503)]) assert.equal(orderRejection(failure), null)
  assert.equal(orderRejection(reject(404), true), null)
  assert.equal(orderRejection(reject(403), true), null)
  assert.ok(orderRejection(reject(1009000102), true))
})

test('Lỗi báo giá không đổ cho voucher khi món hết hàng', () => {
  assert.doesNotMatch(quoteFailure(reject(1009000102)), /giảm giá/)
  assert.match(quoteFailure(reject(1009000103)), /giảm giá/)
  assert.equal(quoteFailure(reject(404)), null)
})

test('Số lượng còn thêm được không vượt tồn kho và 999', () => {
  for (const [stock, inCart, expected] of [[5, 2, 3], [5, 7, 0], [2000, 0, 999], [2000, 999, 0], [0, 0, 0], ['abc', 0, 0], [null, 0, 0]]) {
    assert.equal(remainingQuantity(stock, inCart), expected)
  }
})

test('Giá trong giỏ theo báo giá mới', () => {
  const lines = [{ key: 'a', price: 1000 }, { key: 'b', price: 2000 }]
  assert.deepEqual(repriceCart(lines, [{ key: 'a', unitPrice: 1500 }]), [{ key: 'a', price: 1500 }, { key: 'b', price: 2000 }])
})

test('Hai tab không làm mất biên nhận và đơn đang gửi của nhau', () => {
  const mine = { requestId: 'r1', orderId: 'o1', at: 2 }, other = { requestId: 'r2', orderId: 'o2', at: 3 }
  const pending = { requestId: 'r3' }
  assert.deepEqual(mergeStoredOrders({ pending, receipts: [other] }, null, [mine], 'r1'), { pending, receipts: [other, mine] })
  assert.deepEqual(mergeStoredOrders({ pending: { requestId: 'r1' }, receipts: [] }, null, [mine], 'r1'), { pending: null, receipts: [mine] })
  assert.deepEqual(mergeStoredOrders('', pending, []), { pending, receipts: [] })
})

test('Báo giá giao hàng dùng giá của quán, từ chối dữ liệu lệch', () => {
  const requested = [{ productId: 1, sku: 'M', quantity: 2 }]
  const quote = { shopId: 9, destinationId: 'd', distanceMeters: 1500, currency: 'VND', simulated: true, deliveryFee: '15000', minimumOrderAmount: '35000',
    subtotal: '70000', total: '85000', items: [{ productId: 1, sku: 'M', quantity: 2, name: 'Trà', unitPrice: '35000', lineTotal: '70000' }] }
  assert.equal(reconcileDelivery(quote, 9, 'd', requested).total, 85000)
  for (const change of [{ total: '85001' }, { shopId: 8 }, { destinationId: 'x' }, { simulated: false }, { currency: 'CNY' }, { items: [] }, { deliveryFee: '1.5' }]) {
    assert.equal(reconcileDelivery({ ...quote, ...change }, 9, 'd', requested), null, JSON.stringify(change))
  }
})

test('Báo giá tại bàn: từ chối thiếu món, sai tổng, sai ghi chú, giảm giá thành 0 đồng', () => {
  const at = { id: 3, shopId: 9 }, requested = [{ productId: 1, sku: 'M', quantity: 1, note: 'Ít đá' }]
  const quote = { currency: 'VND', tableId: 3, shopId: 9, subtotal: '30000', discount: '5000', total: '25000',
    items: [{ productId: 1, sku: 'M', quantity: 1, name: 'Trà', unitPrice: '30000', lineTotal: '30000', note: 'Ít đá' }] }
  assert.equal(reconcileQuote(quote, at, requested, true).total, 25000)
  assert.equal(reconcileQuote(quote, at, requested, false), null)
  for (const change of [{ total: '24999' }, { discount: '30000', total: '0' }, { tableId: 4 }, { items: [{ ...quote.items[0], note: 'Khác' }] }]) {
    assert.equal(reconcileQuote({ ...quote, ...change }, at, requested, true), null)
  }
})

test('Món không có tùy chọn: không có nhóm để chọn, SKU gửi đi là chuỗi rỗng và khớp với báo giá', () => {
  // Đúng dạng backend trả cho món lưu với "Tùy chọn món: không": không nhóm nào, một dòng giá với SKU rỗng.
  const product = { id: 7, productAttr: [], productValue: { '': { sku: '', price: 25000, stock: 9 } } }
  const groups = getOptionGroups(product)
  assert.deepEqual(groups, [])
  const selected = resolveSelection(product, groups, [])
  assert.deepEqual(selected, { sku: '', price: 25000, stock: 9 })
  const requested = [{ productId: 7, sku: selected.sku, quantity: 2 }]
  const quote = { currency: 'VND', tableId: 3, shopId: 91001, total: '50000', items: [
    { productId: 7, sku: '', quantity: 2, name: 'Cà phê đen', unitPrice: '25000', lineTotal: '50000', note: null, options: [] }] }
  assert.equal(reconcileQuote(quote, { id: 3, shopId: 91001 }, requested).total, 50000)
})

test('Chọn SKU không phụ thuộc thứ tự tùy chọn, tiền VND là số nguyên không âm', () => {
  const product = { productValue: { 'M,Ít đá': { price: 1 }, 'L,Ít đá': { price: 2 } } }
  const groups = [{ values: ['Ít đá'] }, { values: ['M', 'L'] }]
  assert.equal(resolveSelection(product, groups, ['Ít đá', 'L']).price, 2)
  assert.equal(resolveSelection(product, groups, ['Ít đá', 'XL']), null)
  assert.deepEqual(['30000', '30000.00', 30000, -1, '1.5', '', null, 1e10].map(vndAmount), [30000, 30000, 30000, null, null, null, null, null])
})
