// Giờ bán: trạng thái nhận đơn ở trang khách và phần nhập giờ trong Admin. Phần tính giờ nằm ở ShopHoursTest của backend.
import test from 'node:test'
import assert from 'node:assert/strict'
import { closedByRejection, closedNotice, nextCheckDelay, notAcceptingCode } from '../../yshop-drink-uniapp-vue3/pages/table-menu/ordering.mjs'
import { orderRejection } from '../../yshop-drink-uniapp-vue3/pages/table-menu/cart.mjs'
import { closesNextDay, describeMoment, draftRequest, fullWeek, missingField, nextWindow, vietnamEpoch, vietnamTime } from '../../yshop-drink-vue3/src/views/mall/store/shop/hours.mjs'

const message = 'Quán đang ngoài giờ nhận đơn. Nhận đơn lại lúc 07:00 ngày mai.'
const reject = (code, msg) => ({ data: { code, msg } })

test('Trang khách khóa nút gửi khi quán không nhận đơn, không khóa với máy chủ bản cũ', () => {
  assert.deepEqual(closedNotice({ state: 'OUTSIDE_HOURS', message, reopensAt: 1800000000000 }), { message, reopensAt: 1800000000000 })
  for (const state of ['PAUSED', 'DAY_OFF', 'TRẠNG_THÁI_MỚI']) assert.match(closedNotice({ state }).message, /hỏi nhân viên/)
  assert.equal(closedNotice({ state: 'PAUSED', message }).reopensAt, null)
  for (const value of [undefined, null, {}, 'PAUSED', { state: 'OPEN' }, { state: null }]) assert.equal(closedNotice(value), null)
})

test('Quán đóng lúc khách bấm gửi: báo đúng lý do và mở lại giỏ, kể cả khi đang gửi lại', () => {
  for (const uncertain of [false, true]) {
    const text = orderRejection(reject(notAcceptingCode, message), uncertain)
    assert.ok(text.startsWith(message)); assert.match(text, /chưa được gửi/)
  }
  assert.deepEqual(closedByRejection(reject(notAcceptingCode, message)), { message, reopensAt: null })
  assert.match(closedByRejection(reject(String(notAcceptingCode))).message, /hỏi nhân viên/)
  for (const failure of [undefined, new Error('Network'), reject(403), reject(1009000102), { status: 0 }]) assert.equal(closedByRejection(failure), null)
  assert.equal(orderRejection(reject(500, message)), null, 'chưa rõ kết quả thì vẫn giữ yêu cầu cũ')
})

test('Hỏi lại máy chủ không dày quá và không chờ quá một phút, dù đồng hồ điện thoại lệch', () => {
  const now = 1800000000000
  for (const [reopensAt, expected] of [[null, 60000], [now + 20000, 21000], [now, 5000], [now - 86400000, 5000], [now + 86400000, 60000]])
    assert.equal(nextCheckDelay({ reopensAt }, now), expected)
})

test('Giờ nhập và hiện ra là giờ Việt Nam dù máy đặt múi giờ khác', () => {
  const zone = process.env.TZ
  try {
    for (const name of ['Asia/Ho_Chi_Minh', 'America/New_York', 'UTC']) {
      process.env.TZ = name
      assert.equal(vietnamEpoch('2027-01-05 00:30'), Date.UTC(2027, 0, 4, 17, 30))
      assert.deepEqual(vietnamTime(Date.UTC(2027, 0, 4, 17, 0)), { day: '2027-01-05', time: '00:00' })
      assert.equal(describeMoment(vietnamEpoch('2027-01-04 15:30'), vietnamEpoch('2027-01-04 09:00')), '15:30')
      assert.equal(describeMoment(vietnamEpoch('2027-01-05 00:10'), vietnamEpoch('2027-01-04 23:50')), '00:10 ngày 05/01')
    }
  } finally {
    if (zone === undefined) delete process.env.TZ
    else process.env.TZ = zone
  }
  for (const text of ['', undefined, null, '2027-01-05', '2027-13-05 00:30']) assert.equal(vietnamEpoch(text), undefined)
})

test('Màn nhập giờ: đủ bảy ngày, khung mới nối tiếp, báo chỗ còn thiếu, gửi đi gọn', () => {
  const stored = [{ weekday: 7, windows: [{ opensAt: '08:00', closesAt: '12:00' }] }]
  const week = fullWeek(stored)
  assert.deepEqual(week.map(({ weekday, windows }) => [weekday, windows.length]), [[1, 0], [2, 0], [3, 0], [4, 0], [5, 0], [6, 0], [7, 1]])
  week[6].windows[0].opensAt = '09:00'
  assert.equal(stored[0].windows[0].opensAt, '08:00', 'bản nháp không sửa dữ liệu đã tải')

  assert.deepEqual(nextWindow([]), { opensAt: '07:00', closesAt: '22:00' })
  assert.deepEqual(nextWindow(week[6].windows), { opensAt: '12:00', closesAt: '22:00' })
  assert.deepEqual(nextWindow([{ opensAt: '18:00', closesAt: '02:00' }]), { opensAt: '07:00', closesAt: '22:00' })
  for (const [opensAt, closesAt, expected] of [['18:00', '02:00', true], ['07:00', '07:00', true], ['07:00', '22:00', false], ['07:00', '', false]])
    assert.equal(closesNextDay({ opensAt, closesAt }), expected)

  const draft = { weeklyEnabled: true, weekly: week, specialDays: [{ day: '2027-01-05', note: '  ', windows: [] }] }
  assert.equal(missingField(draft), '')
  assert.deepEqual(draftRequest(draft), { weeklyEnabled: true, weekly: [week[6]], specialDays: [{ day: '2027-01-05', windows: [] }] })
  assert.match(missingField({ ...draft, specialDays: [{ day: '', windows: [] }] }), /chưa chọn ngày/)
  assert.match(missingField({ ...draft, weekly: [{ weekday: 7, windows: [{ opensAt: '07:00', closesAt: '' }] }] }), /Chủ nhật/)
})
