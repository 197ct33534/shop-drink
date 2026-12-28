// In tem cả đơn: đủ ly khi đơn nằm trên nhiều trang, bỏ qua tem người khác vừa nhận, dừng khi mất mạng.
import test from 'node:test'
import assert from 'node:assert/strict'
import { changeCups, confirmable, cupList, loadOrderCups, PAGE_SIZE } from '../../yshop-drink-vue3/src/views/mall/order/storeOrder/labelBatch.mjs'

const cups = (count, change = {}) => Array.from({ length: count }, (_, i) => ({ id: 100 + i, cupNumber: i + 1, totalCups: count, status: 'PENDING', attempt: 0, ...change }))
const pages = all => async (pageNo, size) => ({ list: all.slice((pageNo - 1) * size, pageNo * size), total: all.length })
const numbers = list => list.map(cup => cup.cupNumber)

test('Tải đủ ly qua nhiều trang và xếp đúng thứ tự', async () => {
  const all = cups(PAGE_SIZE * 2 + 5)
  assert.deepEqual(numbers(await loadOrderCups(pages([...all].reverse()))), numbers(all))
  assert.deepEqual(numbers(await loadOrderCups(pages(cups(PAGE_SIZE)))).length, PAGE_SIZE)
  assert.deepEqual(await loadOrderCups(pages([])), [])
})

test('Danh sách thiếu ly hoặc trùng ly thì báo, không trả về bản thiếu', async () => {
  const all = cups(20)
  await assert.rejects(loadOrderCups(pages(all.slice(0, 19))), /19\/20 ly/)
  await assert.rejects(loadOrderCups(pages([...all.slice(0, 19), all[3]])), /19\/20 ly/)
})

test('Tem người khác vừa nhận được bỏ qua, các tem khác vẫn nhận theo thứ tự', async () => {
  const sent = []
  const result = await changeCups(cups(5), async cup => {
    sent.push(cup.cupNumber)
    if ([2, 4].includes(cup.cupNumber)) throw Object.assign(new Error('Trạng thái tem đã thay đổi.'), { code: 409 })
    return { id: cup.id, status: 'UNKNOWN', attempt: cup.attempt + 1 }
  })
  assert.deepEqual([sent, numbers(result.done), numbers(result.taken), result.left, result.error], [[1, 2, 3, 4, 5], [1, 3, 5], [2, 4], [], undefined])
  assert.ok(result.done.every(cup => cup.status === 'UNKNOWN' && cup.attempt === 1 && cup.totalCups === 5))
})

test('Mất mạng hoặc đóng cửa sổ in thì dừng, không giữ lượt của các ly sau', async () => {
  let calls = 0; const failure = new Error('Network Error')
  const broken = await changeCups(cups(5), async cup => { calls++; if (cup.cupNumber === 3) throw failure; return {} })
  assert.deepEqual([calls, numbers(broken.done), numbers(broken.left), broken.error], [3, [1, 2], [3, 4, 5], failure])
  let closed = false
  const stopped = await changeCups(cups(5), async cup => { closed = cup.cupNumber === 2; return {} }, () => closed)
  assert.deepEqual([numbers(stopped.done), numbers(stopped.left), stopped.error], [[1, 2], [3, 4, 5], undefined])
})

test('Chỉ xác nhận tem in từ màn hình này, đúng lần in', () => {
  const all = cups(6, { status: 'UNKNOWN', attempt: 1 }); all[4].status = 'FAILED'; all[5].status = 'PRINTED'
  const mine = new Map([[100, 1], [101, 1], [102, 1], [104, 1], [105, 1]]); all[2].attempt = 2
  const own = confirmable(all, mine)
  assert.deepEqual([own.own, numbers(own.cups), numbers(own.others)], [true, [1, 2], [3, 4]])
  const reloaded = confirmable(all, new Map())
  assert.deepEqual([reloaded.own, numbers(reloaded.cups), reloaded.others], [false, [1, 2, 3, 4], []])
})

test('Danh sách ly viết gọn', () => {
  const list = (...n) => cupList(n.map(cupNumber => ({ cupNumber })))
  assert.deepEqual([list(1, 2, 3, 4, 7), list(5), list(3, 1), list(10, 9), list()], ['1–4, 7', '5', '1, 3', '9–10', ''])
})
