// Dựng phiếu tính tiền cho giấy cuộn 58 mm và 80 mm. Tách khỏi màn hình để kiểm thử bằng node --test.

/** Bề rộng in được của máy in nhiệt phổ biến, nhỏ hơn khổ giấy. */
const PRINTABLE = { 58: 48, 80: 72 }

/** @param {unknown} value */
const escapeHtml = (value) =>
  String(value ?? '').replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;').replaceAll("'", '&#39;')

/** @param {string} value */
const money = (value) => value.replace(/\B(?=(\d{3})+(?!\d))/g, '.')

const time = new Intl.DateTimeFormat('vi-VN', {
  timeZone: 'Asia/Ho_Chi_Minh', day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit', hourCycle: 'h23'
})
/** @param {number} value */
const at = (value) => {
  const part = Object.fromEntries(time.formatToParts(new Date(value)).map(({ type, value }) => [type, value]))
  return `${part.day}/${part.month}/${part.year} ${part.hour}:${part.minute}`
}

/** @type {Record<string, string>} */
const METHODS = { cash: 'Tiền mặt', bank_transfer: 'Chuyển khoản', mixed: 'Nhiều phương thức', vietqr_simulated: 'VietQR (mô phỏng)' }

/** @param {import('@/api/mall/order/storeOrder/cashShift').OrderSlip} slip */
export function slipHeading(slip) {
  if (slip.kind === 'PAID') return { title: 'PHIẾU TÍNH TIỀN', status: 'ĐÃ THANH TOÁN' }
  if (slip.kind === 'PROVISIONAL') return { title: 'PHIẾU TẠM TÍNH', status: 'CHƯA THANH TOÁN' }
  if (slip.kind === 'PARTIAL') return { title: 'PHIẾU TẠM TÍNH', status: 'ĐÃ THU MỘT PHẦN' }
  const refund = { REFUNDED: 'ĐÃ HOÀN TIỀN', REFUND_REVIEW: 'CHỜ HOÀN TIỀN' }[/** @type {string} */ (slip.paymentStatus)]
  return { title: 'ĐƠN ĐÃ HỦY', status: refund ?? 'CHƯA THU TIỀN' }
}

/** @param {string} label @param {string} value @param {string} [name] */
const row = (label, value, name = '') => `<div class="row ${name}"><span>${label}</span><span>${value}</span></div>`

/** @param {import('@/api/mall/order/storeOrder/cashShift').OrderSlip['items']} items */
const itemRows = (items) => items.map((item) => `
    <div class="item">
      <div class="name">${escapeHtml(item.name)}</div>
      ${item.options.length ? `<div>${item.options.map(escapeHtml).join(' · ')}</div>` : ''}
      ${item.note ? `<div class="note">Ghi chú: ${escapeHtml(item.note)}</div>` : ''}
      ${row(`${item.quantity} x ${money(item.unitPrice)}`, money(item.lineTotal))}
    </div>`).join('')

/** Các lần hoàn từng món. Khoản hoàn khi hủy đơn đã nằm ở dòng trạng thái đầu phiếu. @param {import('@/api/mall/order/storeOrder/cashShift').OrderSlip['refunds']} refunds */
const refundRows = (refunds) => (refunds ?? []).map((refund) =>
  row(`Đã hoàn · ${METHODS[refund.paymentMethod] ?? 'Khác'}`, '-' + money(refund.amount)) +
  `<div>${refund.items.map((item) => `${item.quantity} x ${escapeHtml(item.name)}`).join(', ')}</div>`).join('')

/** @param {string | null} tendered @param {string | null} change */
const tenderedRow = (tendered, change) => (tendered ? `<div>Khách đưa ${money(tendered)}, thối ${money(change ?? '0')}</div>` : '')

/** @param {{ subtotal: string, discount: string }} amounts */
const discountRows = ({ subtotal, discount }) =>
  discount !== '0' ? row('Tiền món', money(subtotal)) + row('Giảm giá', '-' + money(discount)) : ''

/** @param {string} total @param {string} [refunded] */
const afterRefund = (total, refunded) =>
  row('Còn lại sau khi hoàn', money(String(BigInt(total) - BigInt(refunded ?? '0'))) + ' ₫', 'total')

/**
 * Khung chung của mọi phiếu. Chữ do người dùng nhập phải qua escapeHtml trước khi đưa vào đây.
 * @param {{ earlierPrints: number, printedAt: number, shopName: string | null, shopAddress: string | null, shopPhone: string | null }} slip
 * @param {58 | 80} paper
 * @param {{ name: string, title: string, main: string, places: string[], status: string, sections: string[], code?: string }} content
 */
const page = (slip, paper, { name, title, main, places, status, sections, code }) => `<!doctype html>
<html lang="vi"><head><meta charset="utf-8"><title>${name}</title><style>
* { box-sizing: border-box; margin: 0 }
body { width: ${PRINTABLE[paper]}mm; margin: 0 auto; padding: 2mm 0 4mm; color: #000; background: #fff;
  font: ${paper === 58 ? 9 : 10.5}pt/1.3 Arial, "Segoe UI", sans-serif; overflow-wrap: anywhere }
header, footer { text-align: center }
h1 { font-size: 1.25em } h2 { margin-top: 1.5mm; font-size: 1.15em }
.number { font-size: 1.9em; font-weight: bold; line-height: 1.15 }
.status { display: inline-block; margin-top: 1mm; padding: 0.3mm 2mm; border: 0.4mm solid #000; font-weight: bold }
section { margin-top: 2mm; padding-top: 1.5mm; border-top: 0.3mm dashed #000 }
.row { display: flex; justify-content: space-between; gap: 2mm } .row span:last-child { text-align: right; flex-shrink: 0 }
.item + .item { margin-top: 1.5mm } .name, .total, .sum { font-weight: bold } .total { font-size: 1.25em } .note { font-style: italic }
.sum { margin-top: 1mm } .code { font-size: 0.88em }
footer { margin-top: 3mm; font-size: 0.88em }
</style></head><body>
<header>
  <h1>${escapeHtml(slip.shopName)}</h1>
  ${slip.shopAddress ? `<div>${escapeHtml(slip.shopAddress)}</div>` : ''}
  ${slip.shopPhone ? `<div>ĐT: ${escapeHtml(slip.shopPhone)}</div>` : ''}
  <h2>${title}</h2>
  ${slip.earlierPrints > 0 ? `<div class="copy">BẢN IN LẠI · lần ${slip.earlierPrints + 1}</div>` : ''}
  <div class="number">${main}</div>
  ${places.map((place) => `<div>${place}</div>`).join('')}
  <div class="status">${status}</div>
</header>
${sections.map((section) => `<section>${section}</section>`).join('\n')}
<footer>
  ${code ? `<div>Mã đơn ${code}</div>` : ''}
  <div>In lúc ${at(slip.printedAt)}</div>
  <div>Phiếu này không phải hóa đơn điện tử.</div>
  <div>Cảm ơn quý khách!</div>
</footer>
</body></html>`

/**
 * Phiếu của một đơn, hoặc phần của một khách khi có `paymentSeq`.
 * @param {import('@/api/mall/order/storeOrder/cashShift').OrderSlip} slip
 * @param {58 | 80} paper
 */
export function renderOrderSlip(slip, paper) {
  const { title, status } = slipHeading(slip)
  // Đơn tách tiền ghi từng lần thu thay cho một dòng phương thức.
  const payments = (slip.payments ?? []).map((payment) =>
    row(`Lần ${payment.seq} · ${METHODS[payment.paymentMethod] ?? 'Khác'}`, money(payment.amount)) +
    tenderedRow(payment.tendered, payment.change)).join('')
  const refunds = refundRows(slip.refunds)
  const method = !payments && slip.paymentMethod ? METHODS[slip.paymentMethod] ?? 'Khác' : ''
  const guest = slip.paymentSeq !== undefined
  return page(slip, paper, {
    name: `Phiếu đơn ${slip.numberId}`,
    title,
    main: `#${slip.numberId}`,
    places: [escapeHtml(slip.place), ...(guest ? [`Phần của một khách · lần thu ${slip.paymentSeq}`] : [])],
    status,
    code: escapeHtml(slip.orderId),
    sections: [
      row('Giờ đặt', at(slip.createTime)) + (slip.paidAt ? row('Giờ thu', at(slip.paidAt)) : '') +
        (slip.cashier ? row('Thu ngân', escapeHtml(slip.cashier)) : ''),
      itemRows(slip.items) || 'Khách trả theo số tiền, không theo món.',
      `${discountRows(slip)}
  ${row(slip.kind === 'PROVISIONAL' ? 'Phải trả' : guest ? 'Khách này trả' : 'Tổng cộng', money(slip.total) + ' ₫', 'total')}
  ${method ? row('Phương thức', method) : ''}
  ${payments}
  ${slip.kind === 'PARTIAL' ? row('Đã thu', money(slip.collected ?? '0')) + row('Còn phải trả', money(slip.remaining ?? slip.total) + ' ₫', 'total') : ''}
  ${slip.tendered ? row('Khách đưa', money(slip.tendered)) + row('Tiền thối', money(slip.change ?? '0')) : ''}
  ${refunds}
  ${refunds && slip.kind === 'PAID' ? afterRefund(slip.total, slip.refunded) : ''}`
    ]
  })
}

/**
 * Một phiếu cho nhiều đơn của một bàn. Mỗi đơn giữ số nhận món, giờ đặt và mã gốc.
 * @param {import('@/api/mall/order/storeOrder/cashShift').TableSlip} slip
 * @param {58 | 80} paper
 */
export function renderTableSlip(slip, paper) {
  const count = slip.orders.length
  const orders = slip.orders.map((order) => `${row(`<b>Đơn #${order.numberId}</b>`, at(order.createTime))}
  ${itemRows(order.items)}
  ${count > 1 ? discountRows(order) : ''}
  ${count > 1 ? row(`Cộng đơn #${order.numberId}`, money(order.total), 'sum') : ''}
  ${refundRows(order.refunds)}
  <div class="code">Mã đơn ${escapeHtml(order.orderId)}</div>`)
  const receipts = slip.receipts.map((receipt) =>
    row(`${METHODS[receipt.paymentMethod] ?? 'Khác'}${count > 1 ? ` · ${receipt.numbers.map((number) => `#${number}`).join(', ')}` : ''}`,
      money(receipt.amount)) + tenderedRow(receipt.tendered, receipt.change)).join('')
  const cashiers = [...new Set(slip.receipts.map(({ cashier }) => cashier).filter(Boolean))]
  return page(slip, paper, {
    name: `Phiếu ${escapeHtml(slip.place)}`,
    title: slip.settled ? 'PHIẾU TÍNH TIỀN' : 'PHIẾU TẠM TÍNH',
    main: escapeHtml(slip.place),
    places: count > 1 ? [`Gộp ${count} đơn`] : [],
    status: slip.settled ? 'ĐÃ THANH TOÁN' : slip.collected === '0' ? 'CHƯA THANH TOÁN' : 'ĐÃ THU MỘT PHẦN',
    sections: [
      ...orders,
      `${discountRows(slip)}
  ${row(count > 1 ? `Tổng ${count} đơn` : 'Tổng cộng', money(slip.total) + ' ₫', 'total')}
  ${receipts}
  ${slip.settled || slip.collected === '0' ? '' : row('Đã thu', money(slip.collected))}
  ${slip.settled ? '' : row('Còn phải trả', money(slip.remaining) + ' ₫', 'total')}
  ${slip.refunded ? row('Đã hoàn', '-' + money(slip.refunded)) : ''}
  ${slip.refunded && slip.settled ? afterRefund(slip.total, slip.refunded) : ''}
  ${cashiers.length ? row('Thu ngân', cashiers.map(escapeHtml).join(', ')) : ''}`
    ]
  })
}
