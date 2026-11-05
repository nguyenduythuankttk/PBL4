import { Check, ExternalLink, MapPin, Pencil, Phone, Plus, Search, Store, Trash2, UtensilsCrossed, X } from 'lucide'
import { api, errorMessage } from '../shared/api.js'
import { initAdmin } from '../shared/layout.js'
import { openBadge, openingHours, rating } from './form.js'
import { btn, confirmDialog, emptyState, formatDateTime, h, icon, loadingBlock, mapsUrl, render, searchableList, setBusy, showError, thumb, toast } from '../shared/ui.js'
import { reviewAuthor } from '../shared/widgets.js'

initAdmin('stores')

const PAGE_SIZE = 10 // backend cho tối đa 30
const list = document.getElementById('list')

const stores = searchableList({
  list,
  search: document.getElementById('search'),
  status: document.getElementById('status'),
  unit: 'quán',
  pageSize: PAGE_SIZE,
  loadingLabel: 'Đang tải danh sách quán…',
  fetch: ({ q, page }) => api('/stores', { query: { q, page, size: PAGE_SIZE }, auth: false }),
  draw,
})

const deleteStore = (s) =>
  confirmDialog({
    title: 'Xoá quán?',
    confirmLabel: 'Xoá quán',
    body: h`<p>Quán <strong class="text-fg">“${s.name}”</strong> và toàn bộ ảnh của quán sẽ bị xoá vĩnh viễn. Menu của quán cũng bị xoá theo.</p>`,
    onConfirm: async () => {
      await api(`/admin/stores/${s.store_id}`, { method: 'DELETE' })
      toast(`Đã xoá quán “${s.name}”`)
      stores.load()
    },
  })

function draw(data, q) {
  if (!data.items.length) {
    render(
      list,
      q
        ? emptyState({ icon: Search, title: 'Không có quán phù hợp', description: `Không tìm thấy quán nào có tên hoặc địa chỉ chứa “${q}”.`, action: h`<button type="button" class="${btn()}" data-clear>Xoá từ khoá</button>` })
        : emptyState({ icon: Store, title: 'Chưa có quán nào', description: 'Thêm quán đầu tiên để bắt đầu xây dựng menu.', action: h`<a href="/stores/new.html" class="${btn('primary')}">${icon(Plus)}Thêm quán</a>` }),
    )
    list.querySelector('[data-clear]')?.addEventListener('click', stores.clear)
    return
  }

  render(
    list,
    h`<div class="hidden overflow-x-auto md:block">
      <table class="w-full text-left text-sm [&_td:first-child]:pl-6 [&_td:last-child]:pr-6 [&_th:first-child]:pl-6 [&_th:last-child]:pr-6">
        <thead class="border-b border-line text-[13px] whitespace-nowrap text-muted">
          <tr>
            <th scope="col" class="px-4 py-3 font-medium">Quán</th>
            <th scope="col" class="px-4 py-3 font-medium">Giờ mở cửa</th>
            <th scope="col" class="px-4 py-3 font-medium">Đánh giá</th>
            <th scope="col" class="px-4 py-3"><span class="sr-only">Thao tác</span></th>
          </tr>
        </thead>
        <tbody class="stagger divide-y divide-line">${data.items.map(
          (s, i) => h`<tr class="transition-colors duration-200 hover:bg-subtle/45">
            <!-- w-full max-w-0: cột tên chiếm phần còn lại, tên dài bị cắt thay vì kéo giãn bảng -->
            <td class="w-full max-w-0 min-w-44 px-4 py-3">
              <a href="/stores/detail.html?id=${s.store_id}" class="flex items-center gap-3">
                ${thumb(s.images?.[0], s.name, 'size-14 shrink-0 rounded-2xl')}
                <span class="min-w-0">
                  <span class="flex items-center gap-2"><span class="truncate font-display text-base font-bold text-fg hover:underline">${s.name}</span><span class="text-xs text-muted tabular">#${s.store_id}</span></span>
                  <span class="mt-0.5 line-clamp-1 text-xs text-muted">${s.address}</span>
                </span>
              </a>
            </td>
            <td class="px-4 py-3 whitespace-nowrap"><div class="flex flex-col items-start gap-1">${openingHours(s)}${openBadge(s)}</div></td>
            <td class="px-4 py-3 whitespace-nowrap">${rating(s)}</td>
            <td class="px-4 py-3">
              <div class="flex justify-end gap-1">
                <a href="/stores/menu.html?id=${s.store_id}" class="${btn('secondary', 'sm')}">${icon(UtensilsCrossed)}Menu</a>
                <a href="/stores/detail.html?id=${s.store_id}&edit=1" class="${btn('ghost', 'icon-sm')}" aria-label="Sửa ${s.name}" title="Sửa">${icon(Pencil)}</a>
                <button type="button" class="${btn('danger-ghost', 'icon-sm')}" data-delete="${i}" aria-label="Xoá ${s.name}" title="Xoá quán">${icon(Trash2)}</button>
              </div>
            </td>
          </tr>`,
        )}</tbody>
      </table>
    </div>

    <ul class="stagger divide-y divide-line md:hidden">${data.items.map(
      (s, i) => h`<li class="p-4">
        <div class="flex gap-3">
          ${thumb(s.images?.[0], s.name, 'size-16 shrink-0 rounded-2xl')}
          <div class="min-w-0 flex-1">
            <a href="/stores/detail.html?id=${s.store_id}" class="line-clamp-2 font-display text-base font-bold text-fg">${s.name}</a>
            <p class="mt-1 flex items-start gap-1 text-xs text-muted">${icon(MapPin, 'mt-px size-3.5')}<span class="line-clamp-2">${s.address}</span></p>
            <div class="mt-2 flex flex-wrap items-center gap-2 text-xs">${openingHours(s)}${openBadge(s)}</div>
          </div>
        </div>
        <div class="mt-3 flex flex-wrap gap-2">
          <a href="/stores/menu.html?id=${s.store_id}" class="${btn('primary', 'sm')}">Menu</a>
          <a href="/stores/detail.html?id=${s.store_id}" class="${btn('secondary', 'sm')}">Chi tiết</a>
          <button type="button" class="${btn('danger-ghost', 'sm')}" data-delete="${i}">Xoá</button>
        </div>
      </li>`,
    )}</ul>

    <div class="border-t border-line px-5 py-4 sm:px-6" data-pages></div>`,
  )
  list.querySelectorAll('[data-delete]').forEach((b) => b.addEventListener('click', () => deleteStore(data.items[Number(b.dataset.delete)])))
}

// ================= quán đề xuất từ người dùng (app Mobile): duyệt thì thành quán thật, từ chối thì xoá =================

const sugEl = document.getElementById('suggestions')

async function loadSuggestions() {
  const header = (count) => h`<div class="px-5 pt-5 sm:px-6 sm:pt-6">
      <h2 class="text-[17px] leading-snug font-bold text-fg">Quán đề xuất chờ duyệt${count}</h2>
      <p class="mt-1 text-sm leading-relaxed text-muted">Quán chỉ hiện trong ứng dụng sau khi được duyệt. Duyệt xong có thể sửa thông tin và thêm menu như quán bình thường.</p>
    </div>`
  render(sugEl, h`${header('')}<div class="p-5 sm:p-6">${loadingBlock('Đang tải quán đề xuất…', 'py-6')}</div>`)
  let items
  try {
    items = await api('/admin/store-suggestions')
  } catch (err) {
    return showError(sugEl, err, loadSuggestions)
  }
  render(
    sugEl,
    h`${header(` (${items.length})`)}<div class="p-5 sm:p-6">${
      !items.length
        ? h`<p class="py-3 text-sm text-muted" role="status">Không có quán đề xuất đang chờ duyệt.</p>`
        : h`<ul class="divide-y divide-line">${items.map(
            (s, i) => h`<li class="flex flex-col gap-4 py-4 first:pt-0 last:pb-0 lg:flex-row lg:items-start lg:justify-between">
              <div class="min-w-0 space-y-2">
                <p class="font-display text-base font-bold text-fg">${s.name}</p>
                <p class="flex items-start gap-1.5 text-sm text-muted">${icon(MapPin, 'mt-0.5 size-4')}<span>${s.address} · <a href="${mapsUrl(s.latitude, s.longitude)}" target="_blank" rel="noreferrer noopener" class="inline-flex items-center gap-1 text-primary hover:underline">Xem bản đồ ${icon(ExternalLink, 'size-3.5')}</a></span></p>
                <p class="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-muted">${openingHours(s)}${s.phone && h`<span class="inline-flex items-center gap-1.5">${icon(Phone)}${s.phone}</span>`}</p>
                ${s.images.length > 0 && h`<ul class="flex flex-wrap gap-2">${s.images.map(
                  (url, j) => h`<li><a href="${url}" target="_blank" rel="noreferrer noopener" class="block rounded-tile">${thumb(url, `${s.name} – ảnh ${j + 1}`, 'size-20 rounded-tile ring-1 ring-edge')}</a></li>`,
                )}</ul>`}
                <div class="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted"><span data-author="${i}"></span><time datetime="${s.created_at}">${formatDateTime(s.created_at)}</time></div>
              </div>
              <div class="flex shrink-0 gap-2">
                <button type="button" class="${btn('danger-ghost')}" data-reject="${i}">${icon(X)}Từ chối</button>
                <button type="button" class="${btn('primary')}" data-approve="${i}">${icon(Check)}Duyệt</button>
              </div>
            </li>`,
          )}</ul>`
    }</div>`,
  )
  sugEl.querySelectorAll('[data-author]').forEach((el) => el.replaceWith(reviewAuthor(items[Number(el.dataset.author)].user_id)))
  const buttons = sugEl.querySelectorAll('[data-approve], [data-reject]')
  sugEl.querySelectorAll('[data-approve]').forEach((b) =>
    b.addEventListener('click', async () => {
      buttons.forEach((x) => (x.disabled = true))
      setBusy(b, true)
      try {
        const store = await api(`/admin/store-suggestions/${items[Number(b.dataset.approve)].suggestion_id}/approve`, { method: 'POST' })
        toast(`Đã thêm quán “${store.name}”`, 'success', { label: 'Xem quán', href: `/stores/detail.html?id=${store.store_id}` })
        loadSuggestions()
        stores.load()
      } catch (err) {
        toast(errorMessage(err), 'danger')
        setBusy(b, false)
        buttons.forEach((x) => (x.disabled = false))
      }
    }),
  )
  sugEl.querySelectorAll('[data-reject]').forEach((b) => {
    const s = items[Number(b.dataset.reject)]
    b.addEventListener('click', () =>
      confirmDialog({
        title: 'Từ chối đề nghị này?',
        confirmLabel: 'Từ chối',
        body: `Đề nghị “${s.name}” sẽ bị xoá và không thành quán.`,
        onConfirm: async () => {
          await api(`/admin/store-suggestions/${s.suggestion_id}`, { method: 'DELETE' })
          toast('Đã từ chối đề nghị')
          loadSuggestions()
        },
      }),
    )
  })
}

loadSuggestions()
