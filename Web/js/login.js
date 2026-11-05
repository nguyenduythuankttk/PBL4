import { ArrowRight, Eye, EyeOff, Lock, Mail, ShieldCheck } from 'lucide'
import { END_REASON_KEY, adminClaims, errorMessage, login } from './shared/api.js'
import { brand, themeToggle } from './shared/layout.js'
import { EMAIL_RE, alertBox, formValues, icon, render, setBusy, showFieldErrors } from './shared/ui.js'

// chỉ cho quay về trang trong cùng site
const nextParam = new URLSearchParams(location.search).get('next')
const next = nextParam?.startsWith('/') && !nextParam.startsWith('//') ? nextParam : '/'

if (adminClaims()) location.replace(next)

const still = matchMedia('(prefers-reduced-motion: reduce)')

render('#brand', brand())
themeToggle(document.getElementById('theme'))
document.getElementById('footnote').insertAdjacentHTML('afterbegin', String(icon(ShieldCheck, 'mt-0.5 size-4')))
// icon đứng ngay sau ô nhập để CSS đổi màu theo ô (input:focus ~ .float-icon)
for (const [id, ic] of [['email', Mail], ['password', Lock]]) {
  document.getElementById(id).insertAdjacentHTML('afterend', String(icon(ic, 'float-icon')))
}

const notice = document.getElementById('notice')
const endReason = sessionStorage.getItem(END_REASON_KEY)
sessionStorage.removeItem(END_REASON_KEY)
if (endReason === 'expired') render(notice, alertBox('Vui lòng đăng nhập lại để tiếp tục.', 'warning', 'Phiên đăng nhập đã hết hạn'))
if (endReason === 'forbidden') render(notice, alertBox('Tài khoản của bạn không còn quyền quản trị.', 'danger', 'Không đủ quyền'))

const password = document.getElementById('password')
const toggle = document.getElementById('toggle-password')
const drawToggle = () => {
  const shown = password.type === 'text'
  render(toggle, icon(shown ? EyeOff : Eye))
  toggle.setAttribute('aria-label', shown ? 'Ẩn mật khẩu' : 'Hiện mật khẩu')
  toggle.setAttribute('aria-pressed', shown)
}
toggle.addEventListener('click', () => {
  password.type = password.type === 'password' ? 'text' : 'password'
  drawToggle()
})
drawToggle()

const form = document.getElementById('login-form')
const submit = document.getElementById('submit')
const submitLabel = document.getElementById('submit-label')
// setBusy trả icon về đầu nút, order-last giữ mũi tên luôn đứng sau chữ
submit.insertAdjacentHTML('beforeend', String(icon(ArrowRight, 'order-last')))

// gợn sóng từ chỗ bấm; bấm bằng bàn phím (Enter trong ô nhập) thì từ giữa nút
submit.addEventListener('click', (e) => {
  if (still.matches) return
  const r = submit.getBoundingClientRect()
  const d = Math.max(r.width, r.height)
  const x = e.detail ? e.clientX - r.left : r.width / 2
  const y = e.detail ? e.clientY - r.top : r.height / 2
  const wave = Object.assign(document.createElement('span'), { className: 'ripple' })
  wave.style.cssText = `width:${d}px;height:${d}px;left:${x - d / 2}px;top:${y - d / 2}px`
  wave.addEventListener('animationend', () => wave.remove())
  submit.prepend(wave)
})

form.addEventListener('submit', async (e) => {
  e.preventDefault()
  const { email } = formValues(form)
  const ok = showFieldErrors(form, {
    email: !email ? 'Nhập email' : !EMAIL_RE.test(email) ? 'Email không hợp lệ' : null,
    password: !password.value ? 'Nhập mật khẩu' : null,
  })
  if (!ok) return
  render(notice, '')
  setBusy(submit, true)
  submitLabel.textContent = 'Đang đăng nhập…'
  try {
    await login(email, password.value)
    location.replace(next)
  } catch (err) {
    render(notice, alertBox(errorMessage(err), 'danger'))
    setBusy(submit, false)
    submitLabel.textContent = 'Đăng nhập'
  }
})

// ================= nền: hạt bụi trôi chậm (giảm chuyển động thì đứng yên) =================

const canvas = document.getElementById('particles')
const ctx = canvas.getContext('2d')
let dots = []
let last = 0

function seed() {
  const dpr = devicePixelRatio || 1
  canvas.width = innerWidth * dpr
  canvas.height = innerHeight * dpr
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  ctx.fillStyle = getComputedStyle(canvas).color
  dots = Array.from({ length: Math.floor((innerWidth * innerHeight) / 12000) }, () => ({
    x: Math.random() * innerWidth,
    y: Math.random() * innerHeight,
    r: Math.random() * 2 + 0.5,
    vx: (Math.random() - 0.5) * 0.6,
    vy: (Math.random() - 0.5) * 0.6,
    a: Math.random() * 0.5 + 0.2,
  }))
}

function draw(t = 0) {
  // đi theo thời gian thật để màn 120Hz không trôi nhanh gấp đôi
  const step = still.matches ? 0 : Math.min((t - last) / 16.7, 3)
  last = t
  ctx.clearRect(0, 0, innerWidth, innerHeight)
  for (const d of dots) {
    d.x = (d.x + d.vx * step + innerWidth) % innerWidth
    d.y = (d.y + d.vy * step + innerHeight) % innerHeight
    ctx.globalAlpha = d.a
    ctx.beginPath()
    ctx.arc(d.x, d.y, d.r, 0, 2 * Math.PI)
    ctx.fill()
  }
  if (!still.matches) requestAnimationFrame(draw)
}

seed()
draw()
addEventListener('resize', () => {
  seed()
  if (still.matches) draw()
})
// đổi sáng / tối: hạt lấy lại màu text-muted
new MutationObserver(() => {
  ctx.fillStyle = getComputedStyle(canvas).color
  if (still.matches) draw()
}).observe(document.documentElement, { attributeFilter: ['class'] })
