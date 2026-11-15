import { Mail, Phone, ShieldCheck } from 'lucide'
import { api, errorMessage, imageFilesError, imageForm } from '../shared/api.js'
import { initAdmin, showUser } from '../shared/layout.js'
import { E164_RE, EMAIL_RE, alertBox, avatar, badge, formValues, h, icon, render, setBusy, showError, showFieldErrors, toast, trackDirty } from '../shared/ui.js'

const { me } = initAdmin('profile')
const content = document.getElementById('content')

async function load() {
  let profile
  try {
    profile = await me
  } catch (err) {
    content.className = ''
    showError(content, err, () => location.reload())
    content.classList.add('card')
    return
  }
  content.replaceChildren(document.getElementById('profile-tpl').content.cloneNode(true))
  drawCard(profile)
  wireAvatar()
  wireForm(profile)
}

function drawCard(p) {
  render('#avatar', avatar(p.username, p.avatar_url, 'size-20 text-xl'))
  render('#card-name', p.username)
  render('#card-role', badge(h`${icon(ShieldCheck, 'size-3.5')} ${p.role === 'admin' ? 'Quản trị viên' : p.role}`, 'primary'))
  render(
    '#card-contact',
    h`<div class="flex items-center gap-2.5"><dt>${icon(Mail, 'size-4 text-muted')}<span class="sr-only">Email</span></dt><dd class="min-w-0 truncate text-fg">${p.email}</dd></div>
      <div class="flex items-center gap-2.5"><dt>${icon(Phone, 'size-4 text-muted')}<span class="sr-only">Số điện thoại</span></dt><dd class="text-fg">${p.phone || h`<span class="text-muted">Chưa có</span>`}</dd></div>`,
  )
  showUser(p)
}

/** Ảnh đại diện: gửi file lên PUT /users/me/avatar, server tải lên R2 rồi lưu link */
function wireAvatar() {
  const file = document.getElementById('avatar-file')
  const button = document.getElementById('avatar-button')
  const error = document.getElementById('avatar-error')
  button.addEventListener('click', () => file.click())
  file.addEventListener('change', async () => {
    const files = [...file.files]
    file.value = ''
    if (!files.length) return
    error.textContent = imageFilesError(files, 1) ?? ''
    if (error.textContent) return
    setBusy(button, true)
    try {
      drawCard(await api('/users/me/avatar', { method: 'PUT', body: imageForm(files) }))
      toast('Đã cập nhật ảnh đại diện')
    } catch (err) {
      error.textContent = errorMessage(err)
    }
    setBusy(button, false)
  })
}

function wireForm(profile) {
  const form = document.getElementById('profile-form')
  const save = document.getElementById('save')
  const reset = document.getElementById('reset')

  let original = profile
  const fill = (p) => {
    form.elements.username.value = p.username
    form.elements.email.value = p.email
    form.elements.phone.value = p.phone ?? ''
  }
  fill(profile)
  const dirty = trackDirty(form, save)
  const syncReset = () => (reset.disabled = save.disabled)
  form.addEventListener('input', syncReset)
  syncReset()
  reset.addEventListener('click', () => {
    fill(original)
    showFieldErrors(form, {})
    dirty.update()
    syncReset()
  })

  form.addEventListener('submit', async (e) => {
    e.preventDefault()
    const v = formValues(form)
    // Khớp UpdateRequest trong Server/internal/user/dto.go
    const ok = showFieldErrors(form, {
      username: v.username.length < 3 ? 'Tên tối thiểu 3 ký tự' : v.username.length > 255 ? 'Tên tối đa 255 ký tự' : null,
      email: !v.email ? 'Nhập email' : !EMAIL_RE.test(v.email) ? 'Email không hợp lệ' : null,
      phone: v.phone && !E164_RE.test(v.phone) ? 'Dùng định dạng quốc tế, ví dụ +84901234567' : null,
    })
    if (!ok) return
    // chỉ gửi trường đã đổi; không gửi chuỗi rỗng: backend sẽ lưu "" vào cột phone (unique) và dễ báo trùng
    const input = {}
    if (v.username !== original.username) input.username = v.username
    if (v.email !== original.email) input.email = v.email
    if (v.phone && v.phone !== (original.phone ?? '')) input.phone = v.phone
    if (!Object.keys(input).length) return toast('Không có thay đổi nào để lưu', 'info')

    render('#form-error', '')
    setBusy(save, true)
    try {
      original = await api('/users/me', { method: 'PATCH', body: input })
      drawCard(original)
      fill(original)
      setBusy(save, false)
      dirty.rebase()
      toast('Đã cập nhật hồ sơ')
    } catch (err) {
      render('#form-error', alertBox(errorMessage(err), 'danger'))
      setBusy(save, false)
      dirty.update()
    }
    syncReset()
  })
}

load()
