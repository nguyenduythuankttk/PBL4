// In mã QR quán (N6-W5): chọn 1 hoặc nhiều quán, hoặc bấm "In QR tất cả quán" -> thẻ A6 (logo S, tên quán, mã QR,
// câu 3 thứ tiếng), mỗi quán 1 trang in.
// Mã QR sinh ngay trên trình duyệt (thư viện qrcode), nội dung san://store/<id>?t=<qr_token> như app đọc khi check-in.
import QRCode from 'qrcode'
import { Printer, Search } from 'lucide'
import { api, errorMessage } from '../shared/api.js'
import { initAdmin } from '../shared/layout.js'
import { btn, fold, h, icon, loadingBlock, render, setBusy, showError, toast } from '../shared/ui.js'
import { demoStoreButton } from './demo.js'

initAdmin('qr')

const storesEl = document.getElementById('stores')
const cardsEl = document.getElementById('cards')
const actions = document.querySelector('[data-actions]')
// quán đã chọn giữ trên URL (?ids=3,5) để mở thẳng trang in cho 1 quán từ chỗ khác
const selected = new Set((new URLSearchParams(location.search).get('ids') ?? '').split(',').map(Number).filter((n) => n > 0))
const qrImages = new Map() // store_id -> ảnh QR (data URL), tải 1 lần mỗi quán
let stores = []
let filter = ''

render(
  actions,
  h`<button type="button" class="${btn('primary')}" data-print-all disabled>${icon(Printer)}In QR tất cả quán</button>
    <button type="button" class="${btn('secondary')}" data-print>${icon(Printer)}In thẻ đã chọn</button>`,
)
const printBtn = actions.querySelector('[data-print]')
printBtn.addEventListener('click', () => window.print())
// 1 lần bấm: chọn mọi quán, lấy mã từng quán lần lượt (quán chưa có mã thì server tạo), vẽ xong thì mở hộp in
const printAllBtn = actions.querySelector('[data-print-all]')
printAllBtn.addEventListener('click', async () => {
  setBusy(printAllBtn, true)
  filter = ''
  for (const s of stores) selected.add(s.store_id)
  drawPicker()
  const drawn = await drawCards()
  setBusy(printAllBtn, false)
  printAllBtn.disabled = !stores.length
  if (drawn) window.print()
})
demoStoreButton(actions, (store) => selectOnly(store.store_id))

async function loadStores() {
  render(storesEl, loadingBlock('Đang tải danh sách quán…'))
  try {
    stores = []
    // server cho tối đa 30 quán mỗi trang
    for (let page = 1; ; page++) {
      const data = await api('/stores', { query: { page, size: 30 }, auth: false })
      stores.push(...data.items)
      if (!data.items.length || stores.length >= data.total) break
    }
  } catch (err) {
    return showError(storesEl, err, loadStores)
  }
  drawPicker()
  drawCards()
}

/** chọn lại 1 quán (vd quán demo vừa tạo) rồi tải lại danh sách */
async function selectOnly(storeId) {
  selected.clear()
  selected.add(storeId)
  qrImages.delete(storeId)
  await loadStores()
}

function syncUrl() {
  const url = new URL(location.href)
  if (selected.size) url.searchParams.set('ids', [...selected].join(','))
  else url.searchParams.delete('ids')
  history.replaceState(null, '', url)
  printBtn.disabled = !selected.size
  printAllBtn.disabled = !stores.length
}

function drawPicker() {
  const shown = stores.filter((s) => !filter || fold(`${s.name} ${s.address}`).includes(fold(filter)))
  render(
    storesEl,
    h`<div class="flex flex-col gap-3 border-b border-line p-4 sm:flex-row sm:items-center sm:px-6">
      <div class="relative min-w-0 flex-1 sm:max-w-sm">
        ${icon(Search, 'pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted')}
        <input type="search" class="input pl-10" placeholder="Lọc theo tên, địa chỉ…" aria-label="Lọc quán" value="${filter}" data-filter>
      </div>
      <p class="text-sm text-muted tabular sm:ml-auto">Đã chọn <strong class="text-fg">${selected.size}</strong> / ${stores.length} quán</p>
      <button type="button" class="${btn('secondary', 'sm')}" data-all>Chọn tất cả</button>
      <button type="button" class="${btn('ghost', 'sm')}" data-none>Bỏ chọn</button>
    </div>
    <ul class="grid max-h-80 gap-1 overflow-y-auto p-3 sm:grid-cols-2 sm:px-5">${shown.map(
      (s) => h`<li><label class="flex min-h-11 cursor-pointer items-start gap-3 rounded-tile px-3 py-2 hover:bg-subtle">
        <input type="checkbox" class="mt-1 size-4 shrink-0" value="${s.store_id}" ${selected.has(s.store_id) ? h`checked` : ''}>
        <span class="min-w-0"><span class="block font-semibold text-fg">${s.name}</span><span class="block truncate text-xs text-muted">#${s.store_id} · ${s.address}</span></span>
      </label></li>`,
    )}</ul>`,
  )
  const input = storesEl.querySelector('[data-filter]')
  input.addEventListener('input', () => {
    filter = input.value.trim().toLowerCase()
    drawPicker()
    const again = storesEl.querySelector('[data-filter]')
    again.focus()
    again.setSelectionRange(again.value.length, again.value.length)
  })
  const setAll = (on) => {
    for (const s of shown) {
      if (on) selected.add(s.store_id)
      else selected.delete(s.store_id)
    }
    drawPicker()
    drawCards()
  }
  storesEl.querySelector('[data-all]').addEventListener('click', () => setAll(true))
  storesEl.querySelector('[data-none]').addEventListener('click', () => setAll(false))
  storesEl.querySelectorAll('input[type=checkbox]').forEach((c) =>
    c.addEventListener('change', () => {
      const id = Number(c.value)
      if (c.checked) selected.add(id)
      else selected.delete(id)
      drawPicker()
      drawCards()
    }),
  )
  syncUrl()
}

/** GET /admin/stores/:id/qr-token: quán chưa có mã thì server tạo; không dùng POST (POST tạo mã mới, thẻ đã in mất hiệu lực) */
async function qrImage(storeId) {
  if (!qrImages.has(storeId)) {
    const res = await api(`/admin/stores/${storeId}/qr-token`)
    qrImages.set(storeId, await QRCode.toDataURL(res.qr_content, { width: 600, margin: 1, errorCorrectionLevel: 'M', color: { dark: '#141a1b', light: '#f3eee0' } }))
  }
  return qrImages.get(storeId)
}

let drawSeq = 0
async function drawCards() {
  const mine = ++drawSeq // chọn nhanh liên tục: chỉ lần vẽ cuối được ghi ra
  const chosen = stores.filter((s) => selected.has(s.store_id))
  if (!chosen.length) {
    return render(
      cardsEl,
      h`<div class="col-span-full flex flex-col items-center py-10 text-center text-muted">
        <img src="/san/illus_qr_card.webp" alt="" class="mb-4 h-auto w-40" decoding="async">
        <p class="text-sm">Chọn quán ở trên để xem trước thẻ QR.</p>
      </div>`,
    )
  }
  const cards = []
  for (const s of chosen) {
    try {
      cards.push(card(s, await qrImage(s.store_id)))
    } catch (err) {
      toast(`Không lấy được mã QR của “${s.name}”: ${errorMessage(err)}`, 'danger')
    }
  }
  if (mine !== drawSeq) return false
  render(cardsEl, h`${cards}`)
  return cards.length > 0
}

// Chữ đo theo bề ngang thẻ (cqi) nên xem trước và bản in A6 cùng tỉ lệ
const card = (s, qr) => h`
  <article class="qr-card card flex flex-col overflow-hidden bg-paper text-ink">
    <div class="grid h-[3.5%] shrink-0 grid-cols-[1fr_2fr_1fr]" aria-hidden="true"><span class="bg-brick"></span><span class="bg-turmeric"></span><span class="bg-moss"></span></div>
    <div class="flex flex-1 flex-col items-center px-[8cqi] pt-[6cqi] pb-[5cqi] text-center">
      <div class="flex items-center gap-[2.5cqi]">
        <img src="/san/bump_logo.webp" alt="" class="w-[13cqi] rounded-full">
        <span class="font-hand text-[10cqi] leading-none">SAN</span>
      </div>
      <h2 class="mt-[4cqi] line-clamp-2 font-hand text-[8.5cqi] leading-[1.1]">${s.name}</h2>
      <div class="mt-[4cqi] rounded-[4cqi] border-[0.8cqi] border-ink p-[2cqi]">
        <img src="${qr}" alt="Mã QR check-in ${s.name}" class="block w-[54cqi]">
      </div>
      <p class="mt-[4.5cqi] text-[4.6cqi] leading-snug font-bold">Quét để check-in<br>Scan to check in<br><span lang="ja">スキャンしてチェックイン</span></p>
      <p class="mt-auto line-clamp-2 text-[3.2cqi] leading-snug opacity-75">${s.address}</p>
    </div>
  </article>`

syncUrl()
loadStores()
