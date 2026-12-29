// VietQR động qua payOS (PAY-05). Chạy riêng với backend ở chế độ payos, xem tests/README.md. payOS ở đây là máy chủ giả.
import test, { after, before, beforeEach } from 'node:test'
import assert from 'node:assert/strict'
import { createHmac } from 'node:crypto'
import { createServer } from 'node:http'
import { BASE, SHOP, admin, app, staff, product, table, tableOrder, sql, one, num, uid } from './lib.mjs'

const PORT = Number(process.env.YSHOP_TEST_PAYOS_PORT)
const skip = PORT ? false : 'cần backend ở chế độ payos và YSHOP_TEST_PAYOS_PORT'
const [owner, cashier, barista] = skip ? [] : await Promise.all(['admin', 'vncashier', 'vnbarista'].map(staff))
/** Khóa trùng với YSHOP_PAYOS_CHANNELS trong tests/README.md. Khóa thứ hai là khóa mẫu trong tài liệu payOS. */
const KEY = 'test-checksum-key-of-shop-91001', DOC_KEY = '1a54716c8f0efb2744fb28b6e38b25da7f67a925d98bc1c18bd8faaecadd7675'
const OTHER_SHOP = 99000091
const ACCOUNT = '0011223344', VIRTUAL = 'VQRQ0001TEST'

// ---- Chữ ký, viết lại theo thư viện Node chính thức để đối chiếu với bản Java
const sorted = object => Object.fromEntries(Object.keys(object).sort().map(key => [key, object[key]]))
const sign = (data, key = KEY) => createHmac('sha256', key).update(Object.entries(sorted(data)).map(([name, value]) => {
  if (Array.isArray(value)) value = JSON.stringify(value.map(sorted))
  return `${name}=${[null, undefined, 'null', 'undefined'].includes(value) ? '' : value}`
}).join('&')).digest('hex')

// ---- payOS giả
const links = new Map(), calls = []
let fault = null
const transaction = (link, change = {}) => ({ reference: 'FT' + uid().slice(0, 12), amount: link.amount, accountNumber: ACCOUNT, description: link.description,
  transactionDateTime: '2026-12-28 09:15:00', virtualAccountName: null, virtualAccountNumber: VIRTUAL, counterAccountBankId: '970436', counterAccountBankName: null,
  counterAccountName: 'NGUYEN VAN A', counterAccountNumber: '999', ...change })
const info = link => ({ id: link.id, orderCode: link.orderCode, amount: link.amount, amountPaid: link.transactions.reduce((sum, { amount }) => sum + amount, 0),
  amountRemaining: 0, status: link.status, createdAt: '2026-12-28T09:00:00+07:00', transactions: link.transactions, cancellationReason: null, canceledAt: null })
const server = createServer(async (request, response) => {
  let raw = ''; for await (const chunk of request) raw += chunk
  const body = raw ? JSON.parse(raw) : null
  calls.push({ method: request.method, url: request.url, headers: request.headers, body })
  const reply = (data, change = {}) => { response.setHeader('content-type', 'application/json'); response.end(JSON.stringify({ code: '00', desc: 'success', data, signature: data && sign(data, data.key), ...change })) }
  const [, , , code, action] = request.url.split('/')
  if (fault === 'hang') { response.writeHead(200, { 'content-type': 'application/json', 'content-length': '500' }); return response.write('{"code":') }
  if (fault === 'down') { response.statusCode = 502; return response.end('<html>bad gateway</html>') }
  if (request.method === 'POST' && !code) {
    if (fault === 'reject') return reply(null, { code: '231', desc: 'Đơn thanh toán đã tồn tại' })
    const link = { ...body, id: uid(), status: 'PENDING', transactions: [] }; links.set(String(body.orderCode), link)
    if (fault === 'slow') await new Promise(done => setTimeout(done, 700))
    const data = { bin: '970418', accountNumber: VIRTUAL, accountName: 'QUAN TEST', amount: body.amount + (fault === 'amount' ? 1 : 0), description: body.description, orderCode: body.orderCode,
      currency: 'VND', paymentLinkId: link.id, status: 'PENDING', expiredAt: body.expiredAt, checkoutUrl: 'https://pay.payos.vn/web/' + link.id, qrCode: '00020101021238570010A000000727' + link.id }
    return reply(data, fault === 'signature' ? { signature: '0'.repeat(64) } : {})
  }
  const link = links.get(code)
  if (!link) return reply(null, { code: '101', desc: 'Không tìm thấy' })
  if (action === 'cancel') {
    if (link.status !== 'PENDING') return reply(null, { code: '20', desc: 'Đơn thanh toán không thể hủy' })
    link.status = 'CANCELLED'
  }
  reply(info(link))
})
before(async () => {
  if (skip) return
  await new Promise(done => server.listen(PORT, '127.0.0.1', done))
  sql(`INSERT INTO yshop_store_shop (id,name,mobile,images,address,address_map,start_time,end_time,lng,lat,notice,status,admin_id)
    SELECT ${OTHER_SHOP},'QA payOS',mobile,images,address,address_map,start_time,end_time,lng,lat,notice,1,'' FROM yshop_store_shop WHERE id=${SHOP} ON DUPLICATE KEY UPDATE status=1`)
})
after(() => { server.closeAllConnections(); server.close() })
beforeEach(() => { fault = null })

// ---- Lối tắt
const check = (result, code = 0) => { assert.equal(result.code, code, `HTTP ${result.http}: ${result.msg} (${result.code}, cần ${code})`); return result.data }
const base = '/order/store-order/'
const act = (order, action, body, token = owner) => admin('PUT', base + 'guest-' + action, { token, body: { id: order.id, shopId: SHOP, ...body } })
const cash = order => act(order, 'cash', { amount: order.total })
const cancel = (order, expectedPaymentStatus, refundMethod) => act(order, 'cancel', { reason: 'Khách đổi ý', expectedPaymentStatus, expectedPreparationStatus: 'PENDING', refundMethod })
const order = async (at = table()) => { const made = await tableOrder({ items: [{ item: product({ price: 30000 }), quantity: 2 }], at }); check(made); return made }
const lookup = (order, path) => app('POST', '/store/table/orders/' + path, { body: { orderId: order.orderId, requestId: order.requestId } })
const qr = async order => check(await lookup(order, 'vietqr'))
const receipt = async order => check(await lookup(order, 'receipt'))
const linkOf = transfer => links.get(transfer.orderCode)
async function ready() { const made = await order(); const transfer = await qr(made); return { made, transfer, link: linkOf(transfer) } }
/** Thông báo như payOS gửi. */
function event(link, change = {}, key = KEY) {
  const data = { orderCode: link.orderCode, currency: 'VND', paymentLinkId: link.id, code: '00', desc: 'Thành công', ...transaction(link), ...change }
  return { code: '00', desc: 'success', success: true, data, signature: sign(data, key) }
}
async function notify(payload) {
  const response = await fetch(BASE + '/app-api/store/payos/webhook', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: typeof payload === 'string' ? payload : JSON.stringify(payload) })
  return { http: response.status, ...await response.json().catch(() => ({})) }
}
const SETTLED = { http: 200, outcome: 'SETTLED', reason: 'MATCHED' }
const review = reason => ({ http: 200, outcome: 'REVIEW', reason })
const ledger = order => sql(`SELECT event_type,method,CAST(amount AS UNSIGNED),actor_id FROM yshop_store_guest_cash_ledger WHERE order_id=${order.id} ORDER BY id`)
const events = order => sql(`SELECT outcome,reason FROM yshop_store_guest_vietqr_event WHERE provider='PAYOS' AND order_id=${order.id} ORDER BY id`)
const paid = order => sql(`SELECT paid,pay_type,pay_time IS NOT NULL FROM yshop_store_order WHERE id=${order.id}`)[0]
const status = transfer => one(`SELECT status FROM yshop_store_payos_link WHERE order_code=${transfer.orderCode}`)
const CAPTURED = [['CAPTURE', 'bank_transfer', '60000', '0']]
async function until(done, message, limit = 8000) {
  for (const start = Date.now(); Date.now() - start < limit;) { if (await done()) return; await new Promise(next => setTimeout(next, 150)) }
  assert.fail('Quá lâu: ' + message)
}
const checkNow = transfer => sql(`UPDATE yshop_store_payos_link SET next_check_at=NOW()-INTERVAL 1 MINUTE WHERE order_code=${transfer.orderCode}`)
/** Đẩy mã về quá khứ, như khi máy chủ đã tắt chừng ấy phút. */
const age = (transfer, minutes) => sql(`UPDATE yshop_store_payos_link SET created_at=created_at-INTERVAL ${minutes} MINUTE, expires_at=expires_at-INTERVAL ${minutes} MINUTE, next_check_at=NOW()-INTERVAL 1 MINUTE WHERE order_code=${transfer.orderCode}`)
const watch = transfer => sql(`SELECT status,next_check_at IS NULL,failed_checks FROM yshop_store_payos_link WHERE order_code=${transfer.orderCode}`)[0]

test('Khách lấy mã đúng số tiền, lấy lại vẫn ra mã cũ', { skip }, async () => {
  const made = await order(); assert.equal((await receipt(made)).transferQr, 'payos')
  const start = calls.length; const transfer = await qr(made); const sent = calls[start]
  assert.deepEqual([sent.method, sent.url, sent.headers['x-client-id'], sent.headers['x-api-key']], ['POST', '/v2/payment-requests', 'test-client-id-91001', 'test-api-key-of-91001'])
  assert.deepEqual([sent.body.amount, sent.body.description, String(sent.body.orderCode)], [60000, ('DH' + made.data.numberId).slice(0, 9), transfer.orderCode])
  const minutes = (sent.body.expiredAt * 1000 - Date.now()) / 60000; assert.ok(minutes > 14 && minutes <= 15, 'hết hạn sau 15 phút, tính bằng giây: ' + minutes)
  const { amount, cancelUrl, description, orderCode, returnUrl } = sent.body
  assert.equal(sent.body.signature, createHmac('sha256', KEY).update(`amount=${amount}&cancelUrl=${cancelUrl}&description=${description}&orderCode=${orderCode}&returnUrl=${returnUrl}`).digest('hex'))
  assert.deepEqual([transfer.amount, transfer.currency, transfer.simulated, transfer.checkoutUrl], ['60000', 'VND', false, 'https://pay.payos.vn/web/' + linkOf(transfer).id])
  assert.ok(transfer.qrCode && transfer.expiresAt > Date.now()); assert.equal((await qr(made)).orderCode, transfer.orderCode); assert.equal(calls.length, start + 1)
  assert.deepEqual([paid(made), ledger(made)], [['0', 'cash', '0'], []], 'lấy mã chưa phải là đã trả')
})

test('Tiền về đúng thì đơn thành đã thu, vào sổ một lần dù báo lặp', { skip }, async () => {
  const { made, transfer, link } = await ready(); const payload = event(link)
  const results = await Promise.all(Array.from({ length: 6 }, () => notify(payload)))
  results.forEach(result => assert.deepEqual(result, SETTLED)); assert.deepEqual(await notify(payload), SETTLED)
  assert.deepEqual([paid(made), ledger(made), events(made), status(transfer)], [['1', 'bank_transfer', '1'], CAPTURED, [['SETTLED', 'MATCHED']], 'PAID'])
  const shown = await receipt(made); assert.equal(shown.paymentStatus, 'PAID'); check(await lookup(made, 'vietqr'), 409)
  // Thu ngân bấm nhận chuyển khoản sau đó thì nhận lại kết quả cũ, không ghi thêm.
  check(await act(made, 'transfer', { amount: '60000' })); check(await cash(made), 409); assert.equal(ledger(made).length, 1)
  const slip = check(await admin('POST', base + 'order-slip/print', { token: owner, body: { id: made.id, shopId: SHOP } }))
  assert.deepEqual([slip.kind, slip.paymentMethod, slip.cashier], ['PAID', 'bank_transfer', 'payOS tự động'])
})

test('Giao dịch mẫu trong tài liệu payOS được nhận mà không ghi gì', { skip }, async () => {
  const data = { orderCode: 123, amount: 3000, description: 'VQRIO123', accountNumber: '12345678', reference: 'TF230204212323', transactionDateTime: '2023-02-04 18:25:00', currency: 'VND',
    paymentLinkId: '124c33293c43417ab7879e14c8d9eb18', code: '00', desc: 'Thành công', counterAccountBankId: '', counterAccountBankName: '', counterAccountName: '', counterAccountNumber: '', virtualAccountName: '', virtualAccountNumber: '' }
  const count = () => num('SELECT COUNT(*) FROM yshop_store_guest_vietqr_event'); const before = count()
  // Chữ ký chép nguyên từ tài liệu, không tính lại ở đây.
  assert.deepEqual(await notify({ code: '00', desc: 'success', success: true, data, signature: '412e915d2871504ed31be63c8f62a149a4410d34c4c42affc9006ef9917eaa03' }), { http: 200, outcome: 'SAMPLE', reason: null })
  assert.equal(count(), before)
})

test('Chữ ký sai, dữ liệu bị sửa hoặc dị dạng thì từ chối bằng mã HTTP, không ghi gì', { skip }, async () => {
  const { made, link } = await ready(); const good = event(link)
  const cases = [[401, { ...good, signature: '0'.repeat(64) }], [401, { ...good, signature: undefined }], [401, { ...good, data: { ...good.data, amount: 1 } }], [401, event(link, {}, 'another-key-another-key-0000')],
    [400, event(link, { description: 'x&amount=1' })], [400, event(link, { amount: 60000.5 })], [400, event(link, { reference: '' })], [400, event(link, { extra: { a: 1 } })],
    [400, '{"data":{"amount":1,"amount":2},"signature":"x"}'], [400, 'không phải JSON'], [400, '[]'], [400, '{"data":"' + 'x'.repeat(20000) + '"}']]
  for (const [http, payload] of cases) assert.equal((await notify(payload)).http, http, JSON.stringify(payload).slice(0, 90))
  assert.deepEqual(await notify({ ...good, code: '01' }), { http: 200, outcome: 'IGNORED', reason: null })
  assert.deepEqual([paid(made)[0], events(made), ledger(made)], ['0', [], []]); assert.deepEqual(await notify(good), SETTLED)
})

for (const [name, change, reason, first] of [
  ['thiếu tiền', { amount: 59999 }, 'AMOUNT_MISMATCH'], ['thừa tiền', { amount: 60001 }, 'AMOUNT_MISMATCH'],
  ['sai tài khoản nhận', { accountNumber: '555', virtualAccountNumber: '556' }, 'RECEIVER_MISMATCH'], ['sai mã yêu cầu', { paymentLinkId: 'f'.repeat(32) }, 'LINK_MISMATCH'],
  ['sai tiền tệ', { currency: 'USD' }, 'CURRENCY_MISMATCH'], ['đã thu tiền mặt', {}, 'ALREADY_PAID', cash], ['đã hủy đơn', {}, 'ORDER_CLOSED', made => cancel(made, 'UNPAID')],
]) test('Tiền về nhưng ' + name + ' thì chờ kiểm tra, không đổi đơn', { skip }, async () => {
  const { made, link } = await ready(); if (first) check(await first(made))
  const state = () => [sql(`SELECT * FROM yshop_store_order WHERE id=${made.id}`), ledger(made)]; const before = state()
  const payload = event(link, change); assert.deepEqual(await notify(payload), review(reason)); assert.deepEqual(await notify(payload), review(reason))
  assert.deepEqual([state(), events(made)], [before, [['REVIEW', reason]]])
})

test('Đơn đã thu một phần thì không lấy được mã, tiền về muộn chờ kiểm tra', { skip }, async () => {
  const { made, link } = await ready(); const [line] = check(await admin('GET', `${base}split-payment?id=${made.id}&shopId=${SHOP}`, { token: owner })).lines
  check(await admin('POST', base + 'split-payment/collect', { token: owner, body: { id: made.id, shopId: SHOP, lines: [{ lineId: line.id, quantity: 1 }], amount: '30000', collected: '0', method: 'cash', requestId: uid() } }))
  check(await lookup(made, 'vietqr'), 409); assert.deepEqual(await notify(event(link)), review('PARTIALLY_PAID')); assert.equal(ledger(made).length, 1)
})

test('Khách chuyển hai lần thì lần sau chờ kiểm tra', { skip }, async () => {
  const { made, link } = await ready(); assert.deepEqual(await notify(event(link)), SETTLED)
  assert.deepEqual(await notify(event(link)), review('ALREADY_PAID')); assert.deepEqual(ledger(made), CAPTURED)
})

test('Mã của kênh khác hoặc không có trong hệ thống được đưa cho chi nhánh của kênh đó', { skip }, async () => {
  const { made, link } = await ready(); const shopOf = reference => sql(`SELECT shop_id,reason,IFNULL(order_id,'-') FROM yshop_store_guest_vietqr_event WHERE reference='${reference}'`)
  const other = event(link, {}, DOC_KEY); assert.deepEqual(await notify(other), review('ORDER_NOT_FOUND')); assert.deepEqual(shopOf(other.data.reference), [[String(OTHER_SHOP), 'ORDER_NOT_FOUND', '-']])
  const unknown = event({ ...link, orderCode: 777, id: uid() }); assert.deepEqual(await notify(unknown), review('ORDER_NOT_FOUND')); assert.deepEqual(shopOf(unknown.data.reference), [[String(SHOP), 'ORDER_NOT_FOUND', '-']])
  assert.deepEqual(paid(made)[0], '0')
})

test('Mã hết hạn thì có mã mới, tiền vào mã cũ vẫn ghi cho đơn', { skip }, async () => {
  const { made, transfer, link } = await ready(); sql(`UPDATE yshop_store_payos_link SET expires_at=NOW()-INTERVAL 1 MINUTE WHERE order_code=${transfer.orderCode}`)
  const next = await qr(made); assert.notEqual(next.orderCode, transfer.orderCode)
  sql(`UPDATE yshop_store_payos_link SET status='CLOSED' WHERE order_code=${transfer.orderCode}`)
  assert.deepEqual(await notify(event(link)), SETTLED); assert.deepEqual(ledger(made), CAPTURED)
  await until(() => status(next) === 'CLOSED', 'mã mới bị hủy vì đơn đã thu'); assert.equal(linkOf(next).status, 'CANCELLED')
  assert.deepEqual(await notify(event(linkOf(next))), review('ALREADY_PAID'))
})

test('Thông báo bị lạc thì máy chủ tự hỏi payOS, báo muộn sau đó không ghi thêm', { skip }, async () => {
  const { made, transfer, link } = await ready(); const payment = transaction(link)
  checkNow(transfer); await until(() => calls.some(({ method, url }) => method === 'GET' && url.endsWith(transfer.orderCode)), 'hỏi trạng thái'); assert.equal(status(transfer), 'PENDING')
  Object.assign(link, { status: 'PAID', transactions: [payment] }); checkNow(transfer); await until(() => paid(made)[0] === '1', 'tự ghi nhận')
  assert.deepEqual([ledger(made), status(transfer)], [CAPTURED, 'PAID'])
  assert.deepEqual(await notify(event(link, payment)), SETTLED); assert.deepEqual([ledger(made), events(made)], [CAPTURED, [['SETTLED', 'MATCHED']]])
})

test('Thu tiền mặt thì mã bị hủy ở payOS, tiền lọt vào trước đó được giữ lại kiểm tra', { skip }, async () => {
  const a = await ready(); check(await cash(a.made)); await until(() => status(a.transfer) === 'CLOSED', 'hủy mã'); assert.equal(a.link.status, 'CANCELLED')
  const b = await ready(); Object.assign(b.link, { status: 'PAID', transactions: [transaction(b.link)] }); check(await cash(b.made))
  await until(() => events(b.made).length, 'thấy tiền'); assert.deepEqual([events(b.made), ledger(b.made).map(row => row[1])], [[['REVIEW', 'ALREADY_PAID']], ['cash']]); await until(() => status(b.transfer) === 'CLOSED', 'đóng mã')
})

test('Máy chủ tắt nhiều ngày rồi hỏi lỗi vẫn không bỏ mã, hỏi được thì ghi tiền', { skip }, async () => {
  const { made, transfer, link } = await ready(); Object.assign(link, { status: 'PAID', transactions: [transaction(link)] })
  fault = 'down'; age(transfer, 3 * 24 * 60); await until(() => Number(watch(transfer)[2]) > 0, 'lần hỏi lỗi')
  assert.deepEqual(watch(transfer).slice(0, 2), ['PENDING', '0']); const list = async token => admin('GET', `${base}guest-vietqr-review/unverified?shopId=${SHOP}`, { token })
  sql(`UPDATE yshop_store_payos_link SET failed_checks=4 WHERE order_code=${transfer.orderCode}`)
  assert.ok(check(await list(cashier)).some(row => row.orderCode === transfer.orderCode && row.orderNumber === made.data.numberId)); check(await list(barista), 403)
  fault = null; checkNow(transfer); await until(() => paid(made)[0] === '1', 'ghi tiền sau khi hỏi được')
  assert.deepEqual(ledger(made), CAPTURED); await until(() => watch(transfer)[1] === '1', 'ngừng theo dõi'); assert.equal(watch(transfer)[2], '0')
})

test('payOS ngừng giữa chừng không làm treo việc hỏi lại', { skip }, async () => {
  const { made, transfer, link } = await ready(); Object.assign(link, { status: 'PAID', transactions: [transaction(link)] })
  fault = 'hang'; const begun = Date.now(); checkNow(transfer); await until(() => Number(watch(transfer)[2]) > 0, 'hết hạn lần gọi', 20000)
  assert.ok(Date.now() - begun > 9000, 'phải là lần gọi bị treo'); fault = null; checkNow(transfer); await until(() => paid(made)[0] === '1', 'ghi tiền')
})

test('Mã hết hạn hoặc đã trả vẫn được theo dõi thêm, bắt được tiền tới muộn và lần chuyển thứ hai', { skip }, async () => {
  const late = await ready(); late.link.status = 'EXPIRED'; age(late.transfer, 20); await until(() => status(late.transfer) === 'CLOSED', 'đóng mã hết hạn')
  assert.equal(watch(late.transfer)[1], '0', 'vẫn còn hẹn hỏi lại'); late.link.transactions = [transaction(late.link)]; checkNow(late.transfer)
  await until(() => paid(late.made)[0] === '1', 'tiền tới muộn'); assert.deepEqual(ledger(late.made), CAPTURED)
  const twice = await ready(); const first = event(twice.link); assert.deepEqual(await notify(first), SETTLED)
  Object.assign(twice.link, { status: 'PAID', transactions: [{ ...transaction(twice.link), reference: first.data.reference }, transaction(twice.link)] })
  age(twice.transfer, 90); await until(() => events(twice.made).length === 2, 'lần chuyển thứ hai'); assert.deepEqual(events(twice.made), [['SETTLED', 'MATCHED'], ['REVIEW', 'ALREADY_PAID']])
  await until(() => watch(twice.transfer)[1] === '1', 'hết thời gian theo dõi')
})

test('Khách sửa nội dung chuyển khoản hoặc payOS trả một dòng hỏng thì khoản đúng vẫn được ghi', { skip }, async () => {
  for (const description of ['DH12 ck=60000', 'tra tien &ban=5']) {
    const { made, link } = await ready(); const payment = transaction(link, { description }); Object.assign(link, { status: 'PAID', transactions: [payment] })
    assert.equal((await notify(event(link, payment))).http, 400); await until(() => paid(made)[0] === '1', 'hỏi lại sau thông báo có dấu bằng'); assert.deepEqual(ledger(made), CAPTURED)
  }
  const { made, transfer, link } = await ready(); Object.assign(link, { status: 'PAID', transactions: [transaction(link, { reference: '' }), transaction(link)] })
  checkNow(transfer); await until(() => paid(made)[0] === '1', 'ghi dòng đúng'); await until(() => Number(watch(transfer)[2]) > 0, 'dòng hỏng được báo')
})

test('payOS lỗi hoặc trả dữ liệu không khớp thì báo thử lại, đơn giữ nguyên', { skip }, async () => {
  const made = await order()
  for (const each of ['down', 'reject', 'signature', 'amount']) {
    fault = each; check(await lookup(made, 'vietqr'), 503)
    assert.deepEqual(sql(`SELECT DISTINCT status FROM yshop_store_payos_link WHERE order_id=${made.id}`), [['CLOSED']], each)
  }
  fault = null; assert.equal((await qr(made)).amount, '60000'); assert.equal(paid(made)[0], '0')
})

test('Bấm lấy mã nhiều lần cùng lúc chỉ tạo một mã, không giữ khóa đơn khi chờ payOS', { skip }, async () => {
  const made = await order(); fault = 'slow'; const start = calls.length
  const asking = Promise.all(Array.from({ length: 5 }, () => lookup(made, 'vietqr'))); await new Promise(done => setTimeout(done, 250))
  const begun = Date.now(); check(await act(made, 'prepare', { preparationStatus: 'PREPARING' })); assert.ok(Date.now() - begun < 400, 'pha chế không phải chờ payOS')
  assert.deepEqual((await asking).map(({ code }) => code).sort(), [0, 409, 409, 409, 409]); assert.equal(calls.slice(start).filter(({ method, url }) => method === 'POST' && url === '/v2/payment-requests').length, 1)
})

test('Tiền về cùng lúc với thu tiền mặt hoặc hủy đơn: chỉ một bên thắng, tiền không mất dấu', { skip }, async () => {
  const seen = new Set()
  for (let round = 0; round < 24; round++) {
    const { made, link } = await ready(); const wait = ms => new Promise(done => setTimeout(done, ms)); const rival = round % 2 ? cash : each => cancel(each, 'UNPAID')
    const [told, desk] = await Promise.all([wait(round % 4 * 2).then(() => notify(event(link))), wait(round % 3 * 2).then(() => rival(made))])
    assert.deepEqual([told.http, told.outcome === 'SETTLED'], [200, desk.code !== 0], `${told.outcome} ${told.reason} / ${desk.code} ${desk.msg}`)
    assert.equal(ledger(made).length, told.outcome === 'SETTLED' || round % 2 ? 1 : 0); assert.equal(events(made).length, 1); seen.add(told.outcome)
  }
  assert.ok(seen.size, [...seen].join())
})

test('Ca và doanh thu tính tiền payOS một lần, hủy đơn thì hoàn bằng chuyển khoản', { skip }, async () => {
  const day = new Date(Date.now() + 7 * 3600_000).toISOString().slice(0, 10)
  const totals = async () => check(await admin('GET', `${base}guest-cash-shift?${new URLSearchParams({ shopId: SHOP, from: day + 'T00:00:00', to: day + 'T23:59:59' })}`, { token: owner }))
  const read = async () => { const { transfer, vietQr } = await totals(); return [Number(transfer.gross), Number(transfer.refund), Number(vietQr.settled), vietQr.simulated, Number(vietQr.review)] }
  const before = await read(); const { made, link } = await ready(); await notify(event(link)); await notify(event(link, { amount: 7000 }))
  assert.deepEqual(await read(), [before[0] + 60000, before[1], 0, false, before[4] + 7000])
  const canceled = check(await cancel(made, 'PAID', 'bank_transfer')); assert.deepEqual([canceled.paymentStatus, canceled.refundedAmount], ['REFUNDED', '60000'])
  assert.deepEqual((await read()).slice(0, 2), [before[0] + 60000, before[1] + 60000])
})

test('Màn kiểm tra thấy số gọi món, số cần thu và ghi chú được; pha chế không xem được', { skip }, async () => {
  const { made, link } = await ready(); await notify(event(link, { amount: 50000, reference: 'FT-' + made.id }))
  const path = base + 'guest-vietqr-review'; const list = () => admin('GET', `${path}?shopId=${SHOP}&reviewed=false&pageNo=1&pageSize=20`, { token: cashier })
  const row = check(await list()).list.find(({ reference }) => reference === 'FT-' + made.id)
  assert.deepEqual([row.orderNumber, row.amount, row.expectedAmount, row.reason], [made.data.numberId, '50000', '60000', 'AMOUNT_SHORT'])
  check(await admin('PUT', path, { token: cashier, body: { id: row.id, shopId: SHOP, reason: 'Đang hỏi khách' } })); assert.ok(check(await list()).list.some(({ id }) => id === row.id), 'mới ghi chú thì vẫn chưa xử lý')
  check(await admin('PUT', path, { token: cashier, body: { id: row.id, shopId: SHOP, action: 'RETURNED', returnedAmount: '50000', returnMethod: 'bank_transfer' } })); assert.ok(!check(await list()).list.some(({ id }) => id === row.id))
  assert.equal(check(await admin('GET', path + '/status', { token: cashier })).mode, 'payos'); check(await admin('GET', path + '/status', { token: barista }), 403)
})

test('Khách không có biên nhận, đơn quầy và đơn giao hàng không lấy được mã', { skip }, async () => {
  const made = await order(); check(await lookup({ ...made, requestId: uid() }, 'vietqr'), 404); check(await lookup({ ...made, orderId: 'x' }, 'vietqr'), 404)
  check(await app('POST', '/store/delivery/orders/vietqr', { body: { orderId: made.orderId, requestId: made.requestId } }), 403)
  check(await app('POST', '/store/table/orders/vietqr/simulated-webhook', { raw: '{}', headers: { 'X-Shop-Drink-Signature': '0'.repeat(64) } }), 403)
})

// ---- PAY-06: xử lý khoản không khớp và đối soát
const REVIEW = base + 'guest-vietqr-review'
const get = async (path, query = {}, token = owner) => admin('GET', `${path}?${new URLSearchParams({ shopId: SHOP, ...query })}`, { token })
const eventId = payload => num(`SELECT id FROM yshop_store_guest_vietqr_event WHERE provider='PAYOS' AND reference_scope='${payload.data.paymentLinkId}' AND reference='${payload.data.reference}'`)
const resolve = (id, decision, token = owner) => admin('PUT', REVIEW, { token, body: { id, shopId: SHOP, ...decision } })
/** Tiền về không khớp. Trả về mã của khoản đó. */
async function odd(link, change = {}) { const payload = event(link, change); const told = await notify(payload); assert.equal(told.outcome, 'REVIEW', told.reason); return eventId(payload) }
const rowOf = async id => check(await get(REVIEW, { pageNo: 1, pageSize: 100 })).list.find(row => row.id === id)
const split = async made => check(await get(base + 'split-payment', { id: made.id }))
const shiftNow = async () => check(await get(base + 'cash-shift/current'))
const openShift = async (openingCash = '100000') => {
  const { shift } = await shiftNow(); if (shift) await closeShift(shift)
  return check(await admin('POST', base + 'cash-shift/open', { token: owner, body: { shopId: SHOP, openingCash } }))
}
const closeShift = async shift => check(await admin('POST', base + 'cash-shift/close', { token: owner, body: { shopId: SHOP, shiftId: shift.id, countedCash: shift.expectedCash, expectedCash: shift.expectedCash } }))
/** Đơn thu nhiều lần: sổ, các lần thu và đơn phải khớp nhau, tiền món và giảm giá cộng lại đúng của đơn. */
const audit = made => assert.deepEqual(sql(`SELECT o.id FROM yshop_store_order o
  JOIN (SELECT order_id,SUM(items_amount) i,SUM(discount) d,SUM(amount) a,SUM(items_amount-discount<>amount) bad FROM yshop_store_order_payment GROUP BY order_id) p ON p.order_id=o.id
  WHERE o.id=${made.id} AND NOT (p.bad=0 AND p.a=o.collected_price AND p.a=(SELECT SUM(amount) FROM yshop_store_guest_cash_ledger WHERE order_id=o.id AND event_type='CAPTURE')
    AND (o.paid=0 OR p.a=o.pay_price AND p.i=o.total_price AND p.d=o.coupon_price))`), [])

test('Khách chuyển thiếu: tính vào đơn rồi thu nốt, hủy thì trả đúng cách từng phần', { skip }, async () => {
  const { made, link } = await ready(); const id = await odd(link, { amount: 40000 })
  const row = await rowOf(id); assert.deepEqual([row.reason, row.due, row.resolvable, row.recordedByHand, row.handled], ['AMOUNT_SHORT', '60000', true, null, null])
  check(await resolve(id, { action: 'APPLY', orderId: made.id, appliedAmount: '40000', reason: 'Khách đọc nhầm' }, cashier))
  const shown = await receipt(made); assert.deepEqual([shown.paymentStatus, shown.remaining], ['PARTIALLY_PAID', '20000']); check(await lookup(made, 'vietqr'), 409)
  const detail = await split(made); assert.deepEqual([detail.splittable, detail.payments[0].items, detail.payments[0].amount], [false, [], '40000']); audit(made)
  const handled = (await rowOf(id)).handled; assert.deepEqual([handled.action, handled.orderNumber, handled.applied, handled.returned], ['APPLY', made.data.numberId, '40000', '0'])
  check(await act(made, 'cash', { amount: '60000' }), 409); check(await act(made, 'cash', { amount: '20000', tendered: '50000' })); audit(made)
  assert.deepEqual([paid(made), ledger(made).map(row => row.slice(1, 3))], [['1', 'mixed', '1'], [['bank_transfer', '40000'], ['cash', '20000']]])
  const slip = check(await admin('POST', base + 'order-slip/print', { token: owner, body: { id: made.id, shopId: SHOP } })); assert.deepEqual(slip.payments.map(({ amount }) => amount), ['40000', '20000'])
  const canceled = check(await cancel(made, 'PAID', 'as_paid')); assert.equal(canceled.refundedAmount, '60000')
  assert.deepEqual(ledger(made).filter(([type]) => type === 'REFUND').map(row => row.slice(1, 3)), [['bank_transfer', '40000'], ['cash', '20000']])
})

test('Đơn có giảm giá, chuyển thiếu hai lần rồi thu nốt vẫn đúng tiền món và giảm giá', { skip }, async () => {
  const total = 60000 - Math.round(60000 * 1251 / 10000); const made = await tableOrder({ items: [{ item: product({ price: 30000 }), quantity: 2 }], total, voucherCode: 'VND06TEST' }); check(made)
  const link = linkOf(await qr(made)); const [a, b] = [await odd(link, { amount: 20000 }), await odd(link, { amount: 32000 })]
  check(await resolve(a, { action: 'APPLY', orderId: made.id, appliedAmount: '20000' })); audit(made)
  // Khoản thứ hai vượt số còn lại một chút: phần dư phải trả lại ngay.
  const due = total - 20000; assert.equal((await rowOf(b)).due, String(due)); const applied = Math.min(32000, due)
  check(await resolve(b, { action: 'APPLY', orderId: made.id, appliedAmount: String(applied), ...(applied < 32000 ? { returnedAmount: String(32000 - applied), returnMethod: 'bank_transfer' } : {}) })); audit(made)
  if (due > 32000) check(await act(made, 'cash', { amount: String(due - 32000) }))
  audit(made); assert.equal(paid(made)[0], '1')
})

test('Khách chuyển thừa: ghi đủ đơn, trả phần dư bằng tiền mặt thì trừ két', { skip }, async () => {
  const shift = await openShift('5000'); const { made, link } = await ready(); const id = await odd(link, { amount: 70000 }); const decision = { action: 'APPLY', orderId: made.id, appliedAmount: '60000', returnedAmount: '10000', returnMethod: 'cash' }
  for (const change of [{ returnedAmount: undefined }, { returnMethod: undefined }, { returnedAmount: '9000' }]) check(await resolve(id, { ...decision, ...change }), 400)
  check(await resolve(id, decision), 409); assert.deepEqual([paid(made)[0], ledger(made), (await rowOf(id)).reviewed], ['0', [], false], 'két không đủ tiền thì không ghi gì')
  check(await admin('POST', base + 'cash-shift/movement', { token: owner, body: { shopId: SHOP, shiftId: shift.id, direction: 'IN', amount: '20000', reason: 'Thêm tiền lẻ', requestId: uid() } }))
  const results = await Promise.all(Array.from({ length: 5 }, () => resolve(id, decision))); results.forEach(result => assert.equal(check(result).outsideShift, false))
  const { shift: now } = await shiftNow(); assert.deepEqual([now.otherOut, now.expectedCash, now.totals.transfer.gross], ['10000', '15000', '60000']); assert.equal(ledger(made).length, 1); assert.deepEqual(paid(made).slice(0, 2), ['1', 'bank_transfer'])
})

test('Trả lại hết: chuyển khoản không đụng sổ, tiền mặt khi chưa mở ca được báo rõ', { skip }, async () => {
  const { shift } = await shiftNow(); if (shift) await closeShift(shift)
  const { made, link } = await ready(); check(await cash(made)); const outside = (await shiftNow()).outside; const before = ledger(made); const [a, b] = [await odd(link), await odd(link, { amount: 5000 })]
  assert.equal(check(await resolve(a, { action: 'RETURNED', returnedAmount: '60000', returnMethod: 'bank_transfer' })).outsideShift, false)
  assert.equal(check(await resolve(b, { action: 'RETURNED', returnedAmount: '5000', returnMethod: 'cash' })).outsideShift, true); assert.deepEqual(ledger(made), before)
  const after = (await shiftNow()).outside; assert.deepEqual([after.entries - outside.entries, after.net - outside.net], [1, -5000], 'người đếm két thấy khoản trả ngoài ca')
})

test('Thu ngân đã ghi tay: nối đúng một giao dịch, giao dịch thứ hai phải trả lại', { skip }, async () => {
  const { made, link } = await ready(); check(await act(made, 'transfer', { amount: '60000' })); const [a, b] = [await odd(link), await odd(link)]
  assert.deepEqual([(await rowOf(a)).recordedByHand, (await rowOf(a)).due], ['60000', null])
  const results = await Promise.all([a, b].map(id => resolve(id, { action: 'RECORDED', orderId: made.id, appliedAmount: '60000' }))); assert.deepEqual(results.map(({ code }) => code).sort(), [0, 409])
  const left = results[0].code ? a : b; assert.equal((await rowOf(left)).recordedByHand, null); check(await resolve(left, { action: 'RETURNED', returnedAmount: '60000', returnMethod: 'bank_transfer' })); assert.equal(ledger(made).length, 1)
  const auto = await ready(); await notify(event(auto.link)); const again = await odd(auto.link); check(await resolve(again, { action: 'RECORDED', orderId: auto.made.id, appliedAmount: '60000' }), 409, 'khoản payOS tự ghi không phải khoản ghi tay')
})

test('Không tra ra đơn thì chọn đơn khác; sai đơn, sai quyền, số cũ đều bị từ chối', { skip }, async () => {
  const { link } = await ready(); const target = await order(); const id = await odd({ ...link, orderCode: 778, id: uid() }, { amount: 60000 }); const decision = { action: 'APPLY', orderId: target.id, appliedAmount: '60000' }
  assert.deepEqual([(await rowOf(id)).orderNumber, (await rowOf(id)).due], [null, null])
  check(await resolve(id, decision, barista), 403); check(await resolve(id, { ...decision, orderId: 999999999 }), 404); check(await resolve(id, { ...decision, orderId: undefined }), 400)
  check(await resolve(id, { ...decision, appliedAmount: '50000' }), 409); check(await resolve(id, { action: 'NOTE' }), 400); check(await resolve(id, { action: 'NOTE', reason: 'a\nb' }), 400); check(await resolve(id, { action: 'XOA' }), 400)
  const canceled = await order(); check(await cancel(canceled, 'UNPAID')); check(await resolve(id, { ...decision, orderId: canceled.id }), 409)
  check(await resolve(id, { action: 'NOTE', reason: 'Đang hỏi khách' })); check(await resolve(id, { action: 'NOTE', reason: 'Khác' }), 409)
  check(await resolve(id, { ...decision, reason: 'Khách bàn bên' })); const row = await rowOf(id); assert.deepEqual([row.reviewReason, row.handled.action], ['Đang hỏi khách · Khách bàn bên', 'APPLY'])
  check(await resolve(id, decision)); check(await resolve(id, { action: 'RETURNED', returnedAmount: '60000', returnMethod: 'cash' }), 409); check(await resolve(id, { action: 'NOTE', reason: 'x' }), 409); assert.equal(ledger(target).length, 1)
  const settled = await ready(); const good = event(settled.link); await notify(good); check(await resolve(eventId(good), { action: 'NOTE', reason: 'x' }), 404)
})

test('Xử lý cùng lúc với thu tiền, giao dịch mới và trả tiền mặt: không ghi thừa, không khóa chéo', { skip }, async () => {
  await openShift('1000000')
  for (let round = 0; round < 12; round++) {
    const { made, link } = await ready(); const [a, b] = [await odd(link, { amount: 40000 }), await odd(link, { amount: 30000 })]; const other = await order(); const over = await ready(); const extra = await odd(over.link, { amount: 61000 })
    const results = await Promise.all([resolve(a, { action: 'APPLY', orderId: made.id, appliedAmount: '40000' }), resolve(b, { action: 'APPLY', orderId: made.id, appliedAmount: '30000' }), cash(made), notify(event(link)), cash(other),
      resolve(extra, { action: 'APPLY', orderId: over.made.id, appliedAmount: '60000', returnedAmount: '1000', returnMethod: 'cash' })])
    for (const result of results) assert.ok(result.outcome ? result.http === 200 : [0, 409].includes(result.code), JSON.stringify(result).slice(0, 200))
    assert.equal(results[4].code, 0); assert.equal(results[5].code, 0)
    const sum = num(`SELECT COALESCE(SUM(amount),0) FROM yshop_store_guest_cash_ledger WHERE order_id=${made.id} AND event_type='CAPTURE'`); assert.ok(sum > 0 && sum <= 60000, String(sum)); audit(made)
    assert.equal(Number(paid(made)[0]), Number(sum === 60000))
  }
})

test('Bảng đối soát ngày: tiền nhận bằng tổng các nơi tiền đã đi', { skip }, async () => {
  const day = new Date(Date.now() + 7 * 3600_000).toISOString().slice(0, 10); const read = async () => check(await get(REVIEW + '/day', { day, pageNo: 1, pageSize: 5 }))
  const balance = ({ summary: s }) => assert.equal(Number(s.received), ['matched', 'applied', 'returned', 'noted', 'pending'].reduce((sum, key) => sum + Number(s[key]), 0))
  const before = await read(); balance(before); const { made, link } = await ready(); await notify(event(link)); const [a, b, c] = [await odd(link, { amount: 1000 }), await odd(link, { amount: 2000 }), await odd(link, { amount: 3000 })]
  check(await resolve(a, { action: 'RETURNED', returnedAmount: '1000', returnMethod: 'bank_transfer' })); check(await resolve(b, { action: 'NOTE', reason: 'Hỏi khách' })); check(await cancel(made, 'PAID', 'bank_transfer'))
  const now = await read(); balance(now); const delta = key => Number(now.summary[key]) - Number(before.summary[key])
  assert.deepEqual(['entries', 'received', 'matched', 'returned', 'noted', 'pending', 'sentOut'].map(delta), [4, 66000, 60000, 1000, 2000, 3000, 61000])
  assert.deepEqual([now.transactions.list.length, now.transactions.list[0].id, now.transactions.total - before.transactions.total], [5, c, 4]); check(await get(REVIEW + '/day', { day: '2026-13-01' }), 400)
  assert.deepEqual((await read()).transactions.list.find(row => row.reference && row.outcome === 'SETTLED').handled, null)
})

test('Tiền payOS báo sau khi đóng ca không đổi ca đã chốt, và được báo khi đóng ca', { skip }, async () => {
  await openShift(); const { made, link } = await ready(); const waiting = await shiftNow(); assert.ok(waiting.openCodes >= 1); const pending = waiting.pendingTransfers
  const other = await ready(); const id = await odd(other.link, { amount: 100 }); assert.equal((await shiftNow()).pendingTransfers, pending + 1)
  assert.ok(check(await get(REVIEW + '/status')).pending >= pending + 1)
  const closed = await closeShift((await shiftNow()).shift); const outside = (await shiftNow()).outsideTransfers; assert.deepEqual(await notify(event(link)), SETTLED)
  const history = check(await get(base + 'cash-shift/history', { pageNo: 1, pageSize: 5 })).list.find(row => row.id === closed.id); assert.deepEqual([history.totals.transfer, history.expectedCash], [closed.totals.transfer, closed.expectedCash])
  const after = (await shiftNow()).outsideTransfers; assert.deepEqual([after.entries - outside.entries, after.net - outside.net], [1, 60000]); assert.equal(paid(made)[0], '1')
  await openShift(); check(await resolve(id, { action: 'APPLY', orderId: other.made.id, appliedAmount: '100' })); assert.equal((await shiftNow()).shift.totals.transfer.gross, '100', 'xử lý ở ca nào thì tính vào ca đó')
})

test('Một khoản ghi tay nhận nhiều lần chuyển, và nhận khoản chuyển dư kèm trả lại', { skip }, async () => {
  const { made, link } = await ready(); check(await act(made, 'transfer', { amount: '60000' })); const [a, b, c] = [await odd(link, { amount: 40000 }), await odd(link, { amount: 20000 }), await odd(link, { amount: 1000 })]
  check(await resolve(a, { action: 'RECORDED', orderId: made.id, appliedAmount: '40000' })); assert.equal((await rowOf(b)).recordedByHand, '20000')
  check(await resolve(b, { action: 'RECORDED', orderId: made.id, appliedAmount: '20000' })); check(await resolve(c, { action: 'RECORDED', orderId: made.id, appliedAmount: '1000' }), 409); assert.equal(ledger(made).length, 1)
  const over = await ready(); check(await act(over.made, 'transfer', { amount: '60000' })); const id = await odd(over.link, { amount: 70000 }); const decision = { action: 'RECORDED', orderId: over.made.id, appliedAmount: '60000' }
  check(await resolve(id, decision), 400); check(await resolve(id, { ...decision, returnedAmount: '10000', returnMethod: 'bank_transfer' })); const { handled } = await rowOf(id); assert.deepEqual([handled.applied, handled.returned], ['60000', '10000']); assert.deepEqual(ledger(over.made).map(row => row[2]), ['60000'])
})

test('Hai nhân viên cùng xử lý một khoản: người sau được báo, không nhận là đã xong', { skip }, async () => {
  const { link } = await ready(); const id = await odd(link, { amount: 1000 }); const decision = { action: 'RETURNED', returnedAmount: '1000', returnMethod: 'bank_transfer' }
  const results = await Promise.all([owner, cashier].map(token => resolve(id, decision, token))); assert.deepEqual(results.map(({ code }) => code).sort(), [0, 409]); assert.match(results.find(({ code }) => code).msg, /đã xử lý khoản này trước.*nhận hai lần/)
  check(await resolve(id, decision, results[0].code ? cashier : owner)); const item = check(await get(REVIEW + '/item', { id })); assert.deepEqual([item.handled.action, item.handled.returned], ['RETURNED', '1000']); check(await get(REVIEW + '/item', { id: 999999999 }), 404)
})

test('Tìm đơn nhận tiền theo số gọi món, bỏ đơn đã thu và đơn 0 đồng', { skip }, async () => {
  const open = await order(); const done = await order(); check(await cash(done)); const free = await tableOrder({ items: [{ item: product({ price: 0 }) }] }); check(free)
  const find = async number => check(await get(REVIEW + '/payable', { number })).map(({ id }) => id); assert.deepEqual(await find(open.data.numberId), [open.id]); for (const each of [done, free]) assert.ok(!(await find(each.data.numberId)).includes(each.id))
  assert.ok((await find('')).includes(open.id)); check(await get(REVIEW + '/payable', { number: "1' OR 1" }), 400); check(await get(REVIEW + '/payable', {}, barista), 403)
})

test('Mã tạo dở quá một giờ được dọn, mã khách vừa bấm lấy thì giữ', async () => {
  const [old, fresh] = [await order(), await order()].map(made => { const code = 900000000000000 + made.id * 1000 + Math.floor(Math.random() * 1000); return { made, code } })
  for (const [item, minutes] of [[old, 61], [fresh, 0]]) sql(`INSERT INTO yshop_store_payos_link (order_code,order_id,shop_id,amount,created_at,expires_at,next_check_at)
    VALUES (${item.code},${item.made.id},${SHOP},60000,NOW()-INTERVAL ${minutes} MINUTE,NOW()+INTERVAL 15 MINUTE,NOW()+INTERVAL 1 MINUTE)`)
  const state = item => sql(`SELECT status,next_check_at IS NULL FROM yshop_store_payos_link WHERE order_code=${item.code}`)[0]
  for (let turn = 0; turn < 40 && state(old)[0] === 'CREATING'; turn++) await new Promise(done => setTimeout(done, 200))
  assert.deepEqual([state(old), state(fresh)], [['CLOSED', '1'], ['CREATING', '0']])
  sql(`DELETE FROM yshop_store_payos_link WHERE order_code=${fresh.code}`)
})
