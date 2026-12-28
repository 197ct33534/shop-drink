export interface CupLabel {
  orderNumber: string | number
  tableLabel: string
  title: string
  options: readonly string[]
  note?: string | null
  cupNumber: number
  totalCups: number
}

export interface CupLabelMedia {
  widthMm: number
  heightMm: number
}

const defaultMedia: CupLabelMedia = { widthMm: 50, heightMm: 30 }

function escapeHtml(value: string | number) {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

export function renderCupLabels(cups: readonly CupLabel[], media = defaultMedia): string {
  const dimensions = [media.widthMm, media.heightMm]
  if (!dimensions.every((size) => Number.isFinite(size) && size >= 20 && size <= 150)) {
    throw new RangeError('Khổ tem phải từ 20 đến 150 mm theo mỗi chiều')
  }
  const [width, height] = dimensions.map((size) => `${size}mm`)
  const labels = cups.map((cup) => `
    <article class="cup">
      <div class="content">
        <div class="heading"><strong>Đơn #${escapeHtml(cup.orderNumber)}</strong>
          <span>Ly ${escapeHtml(cup.cupNumber)}/${escapeHtml(cup.totalCups)}</span></div>
        <div>${/^(?:Bàn|Mang đi)(?:\s|$)/i.test(cup.tableLabel) ? '' : 'Bàn '}${escapeHtml(cup.tableLabel)}</div>
        <div class="title">${escapeHtml(cup.title)}</div>
        <div>${cup.options.map(escapeHtml).join(' · ')}</div>${cup.note ? `
        <div class="note">Ghi chú: ${escapeHtml(cup.note)}</div>` : ''}
      </div>
    </article>`).join('')

  return `<!doctype html>
<html lang="vi"><head><meta charset="utf-8"><title>Tem từng ly</title><style>
@page { size: ${width} ${height}; margin: 0 }
* { box-sizing: border-box }
body { margin: 0; color: #000; background: #fff; font-family: Arial, "Segoe UI", sans-serif }
.cup { width: ${width}; height: ${height}; padding: 2mm; break-inside: avoid; break-after: page }
.cup:last-child { break-after: auto }
.content { font-size: 9pt; line-height: 1.15; overflow-wrap: anywhere }
.heading { display: flex; justify-content: space-between; gap: 1mm }
.heading span { flex-shrink: 0 }
.note { font-style: italic }
.title { margin: 0.7mm 0 0.3mm; font-weight: bold; font-size: 1.15em }
</style></head><body>${labels}</body></html>`
}

function fits(doc: Document, cup: HTMLElement, content: HTMLElement) {
  for (let font = 9; font >= 6; font -= 0.5) {
    content.style.fontSize = `${font}pt`
    const space = doc.defaultView?.getComputedStyle(cup)
    const padding = parseFloat(space?.paddingBottom ?? '0')
    if (content.getBoundingClientRect().bottom + padding <= cup.getBoundingClientRect().bottom + 0.5) return true
  }
  return false
}

function fitCup(doc: Document, cup: HTMLElement): boolean {
  const content = cup.querySelector<HTMLElement>('.content')
  if (!content) return false
  if (fits(doc, cup, content)) return true
  // Ghi chú quá dài không được chặn việc in tem. Pha chế đọc phần đầy đủ trên hàng chờ.
  const note = content.querySelector<HTMLElement>('.note')
  if (!note) return false
  note.textContent = 'Có ghi chú, xem trên màn hình'
  return fits(doc, cup, content)
}

export function fitCupLabels(doc: Document): boolean {
  return Array.from(doc.querySelectorAll<HTMLElement>('.cup')).every((cup) => fitCup(doc, cup))
}

async function writeLabels(popup: Window, cups: readonly CupLabel[], media?: CupLabelMedia) {
  const html = renderCupLabels(cups, media)
  popup.document.open()
  popup.document.write(html)
  popup.document.close()
  await popup.document.fonts.ready
}

export function showPrintNote(popup: Window, note: string) {
  popup.document.title = 'Tem từng ly'
  popup.document.body.textContent = note
}

// Tìm tem dài hơn khổ giấy trước khi nhận lượt, để một ly quá dài không giữ lượt của cả đơn.
export async function findOversizedCups<T extends CupLabel>(
  cups: readonly T[],
  popup: Window,
  media?: CupLabelMedia
): Promise<T[]> {
  await writeLabels(popup, cups, media)
  const labels = Array.from(popup.document.querySelectorAll<HTMLElement>('.cup'))
  return cups.filter((_, index) => !fitCup(popup.document, labels[index]))
}

// A successful result means the browser opened the print dialog.
export async function printCupLabels(
  cups: readonly CupLabel[],
  media?: CupLabelMedia,
  printWindow?: Window
): Promise<boolean> {
  if (!cups.length) return false
  const popup = printWindow ?? window.open('', '_blank')
  if (!popup || popup.closed) return false
  popup.opener = null
  try {
    await writeLabels(popup, cups, media)
    if (!fitCupLabels(popup.document)) {
      throw new RangeError('Nội dung tem quá dài. Hãy chọn khổ tem lớn hơn.')
    }
    popup.focus()
    popup.print()
    return true
  } catch (error) {
    popup.close()
    throw error
  }
}
