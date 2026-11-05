import { ChevronRight, Soup, Store, UtensilsCrossed } from 'lucide'
import { API_ORIGIN, api, errorMessage } from './shared/api.js'
import { checkHealth, initAdmin } from './shared/layout.js'
import { formatTime, h, icon, parsePositiveInt, render, showFieldErrors } from './shared/ui.js'

const { claims, me } = initAdmin('home')

const today = new Intl.DateTimeFormat('vi-VN', { weekday: 'long', day: 'numeric', month: 'long' })
const greeting = (hour) => (hour < 11 ? 'Chào buổi sáng' : hour < 14 ? 'Chào buổi trưa' : hour < 18 ? 'Chào buổi chiều' : 'Chào buổi tối')

render('#today', `${today.format(new Date()).replace(/^./, (c) => c.toUpperCase())}. Tình trạng hệ thống và những việc hay làm.`)
me.then((p) => render('#greeting', h`${greeting(new Date().getHours())}, <span class="text-primary">${p.username}</span>`)).catch(() => {})

// ---------- máy chủ ----------
const recheck = document.getElementById('server-recheck')
async function loadServer() {
  recheck.disabled = true
  recheck.textContent = 'Đang kiểm tra…'
  try {
    const r = await checkHealth()
    const up = r.status === 'ok'
    render('#server-value', h`<span class="flex items-center gap-2.5"><span class="size-2.5 rounded-full ${up ? 'bg-success' : 'bg-danger'}" aria-hidden="true"></span><span class="${up ? '' : 'text-danger'}">${up ? 'Ổn định' : 'Mất kết nối'}</span></span>`)
    render('#server-sub', `${API_ORIGIN.replace(/^https?:\/\//, '')} phản hồi ${r.latencyMs} ms, lúc ${formatTime(r.at)}`)
  } catch (err) {
    render('#server-value', h`<span class="flex items-center gap-2.5"><span class="size-2.5 rounded-full bg-danger" aria-hidden="true"></span><span class="text-danger">Mất kết nối</span></span>`)
    render('#server-sub', errorMessage(err))
  }
  recheck.disabled = false
  recheck.textContent = 'Kiểm tra lại'
}
recheck.addEventListener('click', loadServer)
loadServer()

// ---------- phiên đăng nhập ----------
function drawSession() {
  const exp = claims.exp ? claims.exp * 1000 : null
  const minutesLeft = exp ? Math.max(0, Math.round((exp - Date.now()) / 60_000)) : null
  render('#session-value', minutesLeft === null ? '—' : minutesLeft > 0 ? `${minutesLeft} phút` : 'Sắp gia hạn')
  render('#session-sub', exp ? `Token hết hạn lúc ${formatTime(exp)}, sẽ tự gia hạn.` : 'Tự gia hạn khi token hết hạn.')
}
drawSession()
setInterval(drawSession, 30_000)

// ---------- số quán / món: chỉ cần total nên lấy trang 1 với size 1 ----------
for (const [path, key, unit] of [['/stores', 'stores', 'quán'], ['/foods', 'foods', 'món']]) {
  api(path, { query: { page: 1, size: 1 }, auth: false }).then(
    (r) => render(`#${key}-value`, `${r.total} ${unit}`),
    (err) => {
      render(`#${key}-value`, '—')
      render(`#${key}-sub`, h`<span class="text-danger">${errorMessage(err)}</span>`)
    },
  )
}

// ---------- việc thường làm ----------
const ACTIONS = [
  { href: '/foods/new.html', icon: Soup, title: 'Thêm món ăn', text: 'Tên, label nhận diện, từ khoá tìm kiếm và ảnh' },
  { href: '/stores/new.html', icon: Store, title: 'Thêm quán ăn', text: 'Địa chỉ, toạ độ và giờ mở cửa' },
  { href: '/stores/', icon: UtensilsCrossed, title: 'Sửa menu của quán', text: 'Giá bán theo size, bật hoặc tắt món đang bán' },
]
render(
  '#actions',
  ACTIONS.map(
    (a) => h`<li><a href="${a.href}" class="group flex items-center gap-4 rounded-tile px-3 py-3.5 transition-colors duration-200 hover:bg-subtle/70">
      <span class="grid size-11 shrink-0 place-items-center rounded-full bg-primary-soft text-primary transition-transform duration-200 ease-soft group-hover:scale-105 motion-reduce:transform-none">${icon(a.icon, 'size-5')}</span>
      <span class="min-w-0 flex-1"><span class="block font-display text-base font-bold text-fg">${a.title}</span><span class="block text-[13px] leading-relaxed text-muted">${a.text}</span></span>
      ${icon(ChevronRight, 'size-4 text-muted transition-transform duration-200 ease-soft group-hover:translate-x-0.5 motion-reduce:transform-none')}
    </a></li>`,
  ),
)

// ---------- mở nhanh theo ID ----------
document.querySelectorAll('form[data-quick]').forEach((form) => {
  form.addEventListener('submit', (e) => {
    e.preventDefault()
    const id = parsePositiveInt(form.elements.id.value)
    if (showFieldErrors(form, { id: id ? null : 'Nhập ID là số nguyên dương' })) location.href = `${form.dataset.quick}?id=${id}`
  })
  form.addEventListener('input', () => showFieldErrors(form, {}))
})
