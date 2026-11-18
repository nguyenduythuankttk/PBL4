// Khung chung của các trang quản trị: kiểm tra đăng nhập, sidebar, menu tài khoản, trạng thái API, giao diện sáng/tối
import { ChevronsUpDown, Cpu, LayoutDashboard, LogOut, Menu, Monitor, Moon, ScanEye, Soup, Store, Sun, UserRound, X } from 'lucide'
import { API_ORIGIN, adminClaims, api, isApiError, logout } from './api.js'
import { avatar, btn, h, icon, render, toast } from './ui.js'

// ================= giao diện sáng / tối =================

// cùng key với đoạn script trong <head> mỗi trang; lưu dạng JSON ("dark" có dấu nháy)
const THEME_KEY = 'pbl4.admin.theme'
const THEMES = {
  light: { icon: Sun, label: 'Giao diện sáng', next: 'dark' },
  dark: { icon: Moon, label: 'Giao diện tối', next: 'system' },
  system: { icon: Monitor, label: 'Theo hệ thống', next: 'light' },
}
const media = matchMedia('(prefers-color-scheme: dark)')

function themePreference() {
  try {
    const t = JSON.parse(localStorage.getItem(THEME_KEY))
    return t in THEMES ? t : 'system'
  } catch {
    return 'system'
  }
}

const applyTheme = (p) => document.documentElement.classList.toggle('dark', p === 'dark' || (p === 'system' && media.matches))
media.addEventListener('change', () => applyTheme(themePreference()))

/** Nút đổi giao diện; trình duyệt hỗ trợ View Transitions thì cả trang chuyển màu một lượt (style.css: vt-theme) */
export function themeToggle(button) {
  const draw = () => {
    const p = themePreference()
    const { icon: ic, label, next } = THEMES[p]
    render(button, icon(ic))
    button.title = label
    button.setAttribute('aria-label', `${label}. Bấm để chuyển sang: ${THEMES[next].label.toLowerCase()}`)
  }
  button.addEventListener('click', () => {
    const next = THEMES[themePreference()].next
    const apply = () => {
      localStorage.setItem(THEME_KEY, JSON.stringify(next))
      applyTheme(next)
      draw()
    }
    if (!document.startViewTransition || matchMedia('(prefers-reduced-motion: reduce)').matches) return apply()
    const root = document.documentElement
    root.classList.add('vt-theme')
    document.startViewTransition(apply).finished.finally(() => root.classList.remove('vt-theme'))
  })
  // tab khác đổi giao diện
  addEventListener('storage', (e) => e.key === THEME_KEY && (applyTheme(themePreference()), draw()))
  draw()
}

// ================= thương hiệu =================

/** inverse: dùng trên nền màu nhấn (khay xanh lá dứa đậm) */
export function brandMark(cls = 'size-8', inverse = false) {
  return h`<svg viewBox="0 0 32 32" class="${cls}" aria-hidden="true">
    <circle cx="16" cy="16" r="16" class="${inverse ? 'fill-primary-fg' : 'fill-primary'}"/>
    <path d="M8.5 16.5h15a7.5 7.5 0 0 1-15 0Z" class="${inverse ? 'fill-primary' : 'fill-primary-fg'}"/>
    <path d="M12.5 13c0-1.8 1.3-2.3 1.3-4M16.5 13c0-1.8 1.3-2.3 1.3-4" class="${inverse ? 'stroke-primary' : 'stroke-primary-fg'}" stroke-width="1.7" stroke-linecap="round" fill="none"/>
  </svg>`
}

export const brand = (inverse = false, tagline = true) => h`
  <div class="flex items-center gap-2.5">
    ${brandMark('size-8', inverse)}
    <div class="leading-tight">
      <p class="font-display text-base font-extrabold tracking-[-0.01em] ${inverse ? 'text-primary-fg' : 'text-fg'}">PBL4</p>
      ${tagline && h`<p class="text-xs ${inverse ? 'text-primary-fg/75' : 'text-muted'}">Quản trị món ăn & quán</p>`}
    </div>
  </div>`

// ================= trạng thái API =================

/** GET /health (nằm ngoài /api/v1), kèm thời gian phản hồi */
export async function checkHealth() {
  const started = performance.now()
  const res = await api('/health', { auth: false, root: true })
  return { ...res, latencyMs: Math.round(performance.now() - started), at: Date.now() }
}

function serverStatus(el) {
  const host = API_ORIGIN.replace(/^https?:\/\//, '')
  const draw = (state, ms) => {
    const label = { checking: 'Đang kiểm tra API…', down: 'API mất kết nối', up: 'API đang chạy' }[state]
    const dot = { checking: 'animate-pulse bg-line-strong', down: 'bg-danger', up: 'bg-success' }[state]
    render(
      el,
      h`<p class="flex items-center gap-2">
        <span class="size-1.5 shrink-0 rounded-full ${dot}" aria-hidden="true"></span>
        <span class="${state === 'down' ? 'font-medium text-danger' : ''}">${label}</span>
        ${state === 'up' && h`<span class="ml-auto tabular">${ms} ms</span>`}
      </p>
      <p class="mt-0.5 truncate pl-3.5 font-mono text-[11px] opacity-80" title="${API_ORIGIN}">${host}</p>`,
    )
  }
  const check = () =>
    checkHealth().then(
      (r) => draw(r.status === 'ok' ? 'up' : 'down', r.latencyMs),
      () => draw('down'),
    )
  draw('checking')
  check()
  setInterval(check, 60_000)
}

// ================= sidebar =================

const NAV = [
  {
    title: 'Quản lý',
    items: [
      { key: 'home', href: '/', label: 'Tổng quan', icon: LayoutDashboard },
      { key: 'live', href: '/live/', label: 'Camera nhận diện', icon: ScanEye },
      { key: 'foods', href: '/foods/', label: 'Món ăn', icon: Soup },
      { key: 'stores', href: '/stores/', label: 'Quán ăn & menu', icon: Store },
      { key: 'devices', href: '/devices/', label: 'Thiết bị ESP', icon: Cpu },
    ],
  },
  { title: 'Tài khoản', items: [{ key: 'profile', href: '/profile/', label: 'Hồ sơ của tôi', icon: UserRound }] },
]

const navLink = ({ key, href, label, icon: ic }, active) => {
  const on = key === active
  return h`<li><a href="${href}" ${on ? h`aria-current="page"` : ''}
    class="group relative isolate flex min-h-11 items-center gap-3 rounded-full px-3.5 text-sm font-medium transition-[color,background-color,transform] duration-200 ease-soft active:scale-[0.98] motion-reduce:transform-none ${on ? 'text-fg' : 'text-muted hover:bg-fg/[0.04] hover:text-fg'}">
    ${on && h`<span class="absolute inset-0 -z-10 rounded-full bg-surface shadow-raised ring-1 ring-edge" data-vt="nav-pill" aria-hidden="true"></span>`}
    <span class="flex items-center gap-3" ${on ? h`data-vt="nav-text"` : ''}>${icon(ic, `size-[18px] ${on ? 'text-primary' : 'text-muted group-hover:text-fg'}`)}${label}</span>
  </a></li>`
}

/** Nút tài khoản + menu bật lên. placement up: ở chân sidebar; down: thanh trên cùng, chỉ có ảnh đại diện */
const userMenu = (placement) => h`
  <div class="relative ${placement === 'up' ? 'min-w-0 flex-1' : ''}" data-user-menu="${placement}">
    <button type="button" aria-haspopup="menu" aria-expanded="false" data-user-button
      class="flex min-h-11 items-center gap-2.5 rounded-full transition-colors duration-200 hover:bg-fg/[0.05] aria-expanded:bg-fg/[0.05] ${placement === 'up' ? 'w-full py-1.5 pr-2.5 pl-1.5 text-left' : 'p-1.5'}"></button>
    <div role="menu" hidden data-user-popup
      class="absolute z-50 w-64 animate-menu-in overflow-hidden rounded-card bg-surface p-1.5 shadow-float ring-1 ring-edge ${placement === 'up' ? 'bottom-full left-0 mb-2 origin-bottom-left' : 'top-full right-0 mt-2 origin-top-right'}">
      ${placement === 'down' && h`<div class="px-3.5 pt-2.5 pb-2"><p class="truncate text-sm font-semibold text-fg" data-user-name></p><p class="truncate text-xs text-muted" data-user-email></p></div>`}
      <a href="/profile/" role="menuitem" class="flex min-h-11 items-center gap-2.5 rounded-full px-3.5 text-sm text-fg transition-colors duration-200 hover:bg-subtle">${icon(UserRound, 'size-4 text-muted')} Hồ sơ của tôi</a>
      <button type="button" role="menuitem" data-logout class="flex min-h-11 w-full items-center gap-2.5 rounded-full px-3.5 text-sm text-danger transition-colors duration-200 hover:bg-danger-soft">${icon(LogOut)} Đăng xuất</button>
    </div>
  </div>`

const sidebarContent = (active) => h`
  <div class="flex h-full flex-col">
    <div class="flex h-20 shrink-0 items-center px-6">${brand()}</div>
    <nav class="flex-1 space-y-6 overflow-y-auto px-4 py-4" aria-label="Điều hướng chính">
      ${NAV.map((s) => h`<div><p class="mb-1.5 px-3 text-xs font-medium text-muted">${s.title}</p><ul class="space-y-1">${s.items.map((i) => navLink(i, active))}</ul></div>`)}
    </nav>
    <div class="shrink-0 space-y-3 px-4 pt-3 pb-5">
      <div class="px-3 text-xs text-muted" role="status" data-server-status></div>
      <div class="flex items-center gap-1 border-t border-line pt-3">
        ${userMenu('up')}
        <button type="button" class="${btn('ghost', 'icon')}" data-theme-toggle></button>
      </div>
    </div>
  </div>`

/** Điền tên / email / ảnh đại diện vào các menu tài khoản (gọi lại sau khi sửa hồ sơ) */
export function showUser(me) {
  const name = me?.username ?? 'Quản trị viên'
  document.querySelectorAll('[data-user-menu]').forEach((menu) => {
    const up = menu.dataset.userMenu === 'up'
    const button = menu.querySelector('[data-user-button]')
    render(
      button,
      up
        ? h`${avatar(name, me?.avatar_url, 'size-9 text-xs')}<span class="min-w-0 flex-1 leading-tight"><span class="block truncate text-sm font-medium text-fg">${name}</span><span class="block truncate text-xs text-muted">${me?.email ?? 'Quản trị viên'}</span></span>${icon(ChevronsUpDown, 'size-4 text-muted')}`
        : avatar(name, me?.avatar_url),
    )
    if (!up) button.setAttribute('aria-label', `Tài khoản: ${name}`)
    menu.querySelector('[data-user-name]')?.replaceChildren(name)
    menu.querySelector('[data-user-email]')?.replaceChildren(me?.email ?? '—')
  })
}

function wireUserMenus() {
  document.querySelectorAll('[data-user-menu]').forEach((menu) => {
    const button = menu.querySelector('[data-user-button]')
    const popup = menu.querySelector('[data-user-popup]')
    const set = (open) => {
      popup.hidden = !open
      button.setAttribute('aria-expanded', open)
    }
    button.addEventListener('click', () => set(popup.hidden))
    document.addEventListener('pointerdown', (e) => !menu.contains(e.target) && set(false))
    document.addEventListener('keydown', (e) => e.key === 'Escape' && set(false))
  })
  document.querySelectorAll('[data-logout]').forEach((b) =>
    b.addEventListener('click', async () => {
      await logout()
      location.replace('/login.html')
    }),
  )
}

/**
 * Gọi ở đầu mỗi trang quản trị. Chưa đăng nhập bằng admin thì chuyển về trang đăng nhập.
 * active: mục sidebar đang chọn. Trả { claims, me } — me là Promise hồ sơ (GET /users/me).
 */
export function initAdmin(active) {
  const claims = adminClaims()
  if (!claims) {
    location.replace(`/login.html?next=${encodeURIComponent(location.pathname + location.search)}`)
    // Ném lỗi để dừng script của trang (nếu chạy tiếp sẽ gọi API không có token),
    // nhưng đánh dấu đã xử lý để console không in "Uncaught Error" trong lúc chờ chuyển trang.
    const stop = new Error('Chưa đăng nhập')
    addEventListener('error', (e) => e.error === stop && e.preventDefault())
    throw stop
  }

  const shell = document.getElementById('shell')
  shell.insertAdjacentHTML(
    'beforebegin',
    String(h`
    <a href="#main" class="sr-only z-50 rounded-full bg-primary px-4 py-2 text-primary-fg focus:not-sr-only focus:fixed focus:top-3 focus:left-3">Bỏ qua điều hướng</a>
    <aside class="fixed inset-y-0 left-0 z-30 hidden w-68 bg-canvas lg:block">${sidebarContent(active)}</aside>
    <div class="pointer-events-none fixed inset-0 z-40 lg:hidden" data-drawer>
      <div class="absolute inset-0 bg-[rgb(16_24_19/0.32)] opacity-0 transition-opacity duration-300 ease-soft" data-drawer-backdrop></div>
      <aside inert aria-label="Menu điều hướng" data-drawer-panel
        class="absolute inset-y-2 left-2 w-72 max-w-[85vw] -translate-x-[calc(100%+1rem)] rounded-panel bg-canvas shadow-float ring-1 ring-edge transition-[transform,opacity] duration-300 ease-soft motion-reduce:translate-x-0 motion-reduce:opacity-0">
        <button type="button" class="${btn('ghost', 'icon-sm', 'absolute top-5.5 right-3')}" data-drawer-close aria-label="Đóng menu">${icon(X)}</button>
        ${sidebarContent(active)}
      </aside>
    </div>`),
  )
  // thanh trên cùng chỉ có trên điện thoại / máy tính bảng; màn hình lớn dùng chân sidebar
  shell.insertAdjacentHTML(
    'afterbegin',
    String(h`<header class="sticky top-0 z-20 flex h-16 items-center gap-2 bg-canvas/85 px-4 backdrop-blur-md sm:px-6 lg:hidden">
      <button type="button" class="${btn('ghost', 'icon', '-ml-2')}" data-drawer-open aria-label="Mở menu" aria-expanded="false">${icon(Menu, 'size-5')}</button>
      ${brandMark('size-7')}<span class="font-display text-base font-extrabold text-fg">PBL4</span>
      <div class="ml-auto">${userMenu('down')}</div>
    </header>`),
  )

  // View Transition giữa các trang: chỉ phần tử trong sidebar đang hiện mới được đặt tên (tên phải duy nhất)
  const desktop = matchMedia('(min-width: 64rem)')
  const nameTransitions = () => {
    document.querySelectorAll('[data-vt]').forEach((el) => (el.style.viewTransitionName = ''))
    const root = desktop.matches ? document.querySelector('aside.lg\\:block') : null
    root?.querySelectorAll('[data-vt]').forEach((el) => (el.style.viewTransitionName = el.dataset.vt))
  }
  desktop.addEventListener('change', nameTransitions)
  nameTransitions()
  document.getElementById('main').style.viewTransitionName = 'page'

  // ngăn kéo trên điện thoại
  const drawer = document.querySelector('[data-drawer]')
  const panel = drawer.querySelector('[data-drawer-panel]')
  const openBtn = document.querySelector('[data-drawer-open]')
  const setDrawer = (open) => {
    drawer.classList.toggle('pointer-events-none', !open)
    drawer.querySelector('[data-drawer-backdrop]').classList.toggle('opacity-0', !open)
    panel.classList.toggle('-translate-x-[calc(100%+1rem)]', !open)
    panel.classList.toggle('motion-reduce:opacity-0', !open)
    panel.inert = !open
    openBtn.setAttribute('aria-expanded', open)
    document.body.style.overflow = open ? 'hidden' : ''
  }
  openBtn.addEventListener('click', () => setDrawer(true))
  drawer.querySelector('[data-drawer-backdrop]').addEventListener('click', () => setDrawer(false))
  drawer.querySelector('[data-drawer-close]').addEventListener('click', () => setDrawer(false))
  document.addEventListener('keydown', (e) => e.key === 'Escape' && setDrawer(false))

  document.querySelectorAll('[data-theme-toggle]').forEach(themeToggle)
  document.querySelectorAll('[data-server-status]').forEach(serverStatus)
  wireUserMenus()
  showUser(null)

  const me = api('/users/me')
  me.then(showUser, async (err) => {
    // tài khoản đã bị xoá trong lúc còn phiên
    if (!isApiError(err, 404)) return
    toast('Tài khoản không còn tồn tại, vui lòng đăng nhập lại.', 'danger')
    await logout()
    location.replace('/login.html')
  })
  me.catch(() => {}) // trang tự xử lý lỗi khi cần
  return { claims, me }
}

// tab khác đăng xuất: rời trang quản trị
addEventListener('storage', (e) => {
  if (e.key === 'pbl4.admin.session' && !e.newValue && !location.pathname.startsWith('/login')) location.replace('/login.html')
})
