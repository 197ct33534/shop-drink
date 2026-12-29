// Sơ đồ bàn: thứ tự bàn, thời gian ngồi, tổng thu chung, mã yêu cầu khi gửi lại.
import test from 'node:test'
import assert from 'node:assert/strict'
import { collectable, requestIds, seatedTime, sortTables, slipOrders } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/tables/tableMap.mjs'

const order = (id, total, change = {}) => ({ id, total: String(total), paymentStatus: 'UNPAID', preparationStatus: 'PENDING', ...change })

test('Bàn 2 đứng trước Bàn 10', () => {
  const tables = ['Bàn 10', 'Bàn 2', 'Sân 1', 'Bàn 1'].map(label => ({ label }))
  assert.deepEqual(sortTables(tables).map(table => table.label), ['Bàn 1', 'Bàn 2', 'Bàn 10', 'Sân 1'])
})

test('Thời gian ngồi đọc được ở mọi khoảng', () => {
  const now = Date.UTC(2026, 11, 28, 12); const ago = minutes => seatedTime(now - minutes * 60_000, now)
  assert.deepEqual([0, 5, 60, 95, 1500, -3].map(ago), ['Vừa ngồi', '5 phút', '1 giờ', '1 giờ 35 phút', '1 ngày', 'Vừa ngồi'])
  assert.deepEqual([seatedTime(null, now), seatedTime('hỏng', now)], ['', ''])
})

test('Thu chung chỉ gồm đơn chưa thu và chưa hủy, hoặc đúng các đơn được chọn', () => {
  const orders = [order(1, 30000), order(2, 45000), order(3, 9000, { paymentStatus: 'PAID' }), order(4, 7000, { preparationStatus: 'CANCELED' })]
  const pick = (...ids) => { const result = collectable(orders, new Set(ids)); return [result.orders.map(({ id }) => id), result.total] }
  assert.deepEqual(pick(), [[1, 2], '75000'])
  assert.deepEqual(pick(2, 3), [[2], '45000'])
  assert.deepEqual(pick(3), [[], undefined])
  assert.equal(collectable([order(1, 999_999_999), order(2, 1)]).total, undefined)
})

test('Gửi lại đúng nội dung cũ thì giữ mã yêu cầu, đổi nội dung hoặc đã xong thì mã mới', () => {
  let next = 0; const ids = requestIds(() => 'm' + ++next)
  assert.deepEqual([ids.for({ a: 1 }), ids.for({ a: 1 }), ids.for({ a: 2 })], ['m1', 'm1', 'm2'])
  ids.done()
  assert.equal(ids.for({ a: 2 }), 'm3')
})

test('Thu cả bàn bỏ qua đơn tồn từ ngày trước, chọn đích danh thì vẫn thu được', () => {
  const orders = [order(1, 60000), order(2, 30000)]
  assert.equal(collectable(orders, new Set(), [1]).total, '30000')
  assert.equal(collectable(orders, new Set([1]), [1]).total, '60000')
  assert.equal(collectable([orders[0]], new Set(), [1]).total, undefined)
})

test('Phiếu gộp: cả bàn trừ đơn cũ, hoặc đúng các đơn được chọn, từ hai đơn trở lên', () => {
  const orders = [{ id: 1 }, { id: 2 }, { id: 3 }]
  assert.deepEqual(slipOrders(orders), [1, 2, 3]); assert.deepEqual(slipOrders(orders, new Set(), [1]), [2, 3])
  assert.deepEqual(slipOrders(orders, new Set([1, 3]), [1]), [1, 3])
  assert.deepEqual([slipOrders(orders, new Set([2])), slipOrders([{ id: 1 }]), slipOrders([])], [[], [], []])
})
