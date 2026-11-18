import QRCode from 'qrcode'
import { Check, Copy, Cpu, KeyRound, LocateFixed, MapPin, Pencil, QrCode, Save } from 'lucide'
import { api, errorMessage } from '../shared/api.js'
import { initAdmin } from '../shared/layout.js'
import {
  alertBox,
  btn,
  coordinateError,
  currentPosition,
  emptyState,
  field,
  formValues,
  formatDateTime,
  h,
  icon,
  mapsUrl,
  openModal,
  render,
  searchableList,
  setBusy,
  showFieldErrors,
  toast,
  trackDirty,
} from '../shared/ui.js'

const { claims } = initAdmin('devices')

const PAGE_SIZE = 10
const list = document.getElementById('list')

const devices = searchableList({
  list,
  search: document.getElementById('search'),
  status: document.getElementById('status'),
  unit: 'thiết bị',
  pageSize: PAGE_SIZE,
  loadingLabel: 'Đang tải thiết bị…',
  fetch: ({ q, page }) => api('/admin/devices', { query: { q, page, size: PAGE_SIZE } }),
  draw,
})

const mapLink = (lat, lng, name) =>
  lat == null || lng == null
    ? ''
    : h`<a href="${mapsUrl(lat, lng)}" target="_blank" rel="noopener noreferrer" class="${btn('ghost', 'sm')}" aria-label="${name ? `Xem vị trí ${name} trên Google Maps (tab mới)` : 'Kiểm tra trên Google Maps (tab mới)'}">${icon(MapPin)}${name ? 'Xem bản đồ' : 'Kiểm tra trên Google Maps'}</a>`

function draw(data, q) {
  if (!data.items.length) {
    render(
      list,
      emptyState({
        art: q ? 'search' : 'plate',
        title: q ? 'Không tìm thấy thiết bị' : 'Chưa có thiết bị ESP',
        description: q ? `Không có thiết bị phù hợp với “${q}”. Thử tên khác hoặc mã dạng #12.` : 'Thêm thiết bị đầu tiên và khai báo toạ độ để dễ dàng xác định vị trí.',
        action: q ? h`<button type="button" class="${btn()}" data-clear>Xoá từ khoá</button>` : h`<button type="button" class="${btn('primary')}" data-new>Thêm thiết bị</button>`,
      }),
    )
    list.querySelector('[data-clear]')?.addEventListener('click', devices.clear)
    list.querySelector('[data-new]')?.addEventListener('click', () => deviceDialog())
    return
  }

  render(
    list,
    h`<ul class="divide-y divide-line">${data.items.map(
      (d, i) => h`<li class="flex flex-col gap-4 p-4 sm:px-6 lg:flex-row lg:items-center lg:justify-between">
        <div class="flex min-w-0 gap-3">
          <div class="grid size-11 shrink-0 place-items-center rounded-2xl bg-primary-soft text-primary">${icon(Cpu, 'size-5')}</div>
          <div class="min-w-0">
            <div class="flex flex-wrap items-baseline gap-x-2">
              <h2 class="font-display text-base font-bold break-words text-fg [overflow-wrap:anywhere]">${d.name}</h2>
              <span class="text-xs text-muted">#${d.device_id}</span>
            </div>
            ${d.latitude != null && d.longitude != null
              ? h`<p class="mt-1 text-sm text-muted tabular">Vĩ độ ${d.latitude} · Kinh độ ${d.longitude}</p>`
              : h`<p class="mt-1 text-sm text-muted">Chưa có toạ độ · Cập nhật vị trí cho thiết bị này.</p>`}
            <p class="mt-1 text-xs text-muted">${d.last_seen_at ? `Hoạt động gần nhất: ${formatDateTime(d.last_seen_at)}` : 'Chưa ghi nhận hoạt động'}</p>
          </div>
        </div>
        <div class="flex shrink-0 flex-wrap gap-2">
          ${mapLink(d.latitude, d.longitude, d.name)}
          ${d.owner_id === claims.sub && h`<button type="button" class="${btn('secondary', 'sm')}" data-share="${i}" aria-label="Chia sẻ ${d.name}">${icon(QrCode)}Chia sẻ</button>`}
          <button type="button" class="${btn('secondary', 'sm')}" data-edit="${i}" aria-label="Cập nhật ${d.name}">${icon(Pencil)}Cập nhật</button>
          <button type="button" class="${btn('ghost', 'sm')}" data-rotate="${i}" aria-label="Tạo lại khoá kết nối của ${d.name}">${icon(KeyRound)}Tạo lại khoá</button>
        </div>
      </li>`,
    )}</ul>
    <div class="border-t border-line px-4 py-4 sm:px-6" data-pages></div>`,
  )
  // server chỉ cho chủ thiết bị tạo QR chia sẻ (thiết bị do chính admin này đăng ký)
  list.querySelectorAll('[data-share]').forEach((b) => b.addEventListener('click', () => shareDialog(data.items[Number(b.dataset.share)])))
  list.querySelectorAll('[data-edit]').forEach((b) => b.addEventListener('click', () => deviceDialog(data.items[Number(b.dataset.edit)])))
  list.querySelectorAll('[data-rotate]').forEach((b) => b.addEventListener('click', () => rotateDialog(data.items[Number(b.dataset.rotate)])))
}

/** Khoá bị lộ / quên: tạo khoá mới (POST /admin/devices/:id/rotate-key), khoá cũ hết hiệu lực ngay; khoá mới hiện 1 lần */
function rotateDialog(device) {
  const m = openModal({
    title: 'Tạo lại khoá kết nối',
    description: `${device.name} · #${device.device_id}`,
    size: 'sm',
    body: h`<div class="space-y-3 pb-2 text-sm text-muted">
      <p>Khoá cũ <strong class="text-fg">hết hiệu lực ngay</strong>: máy đang chạy sẽ không gửi được ảnh cho tới khi nạp khoá mới vào firmware.</p>
      <div data-error></div>
    </div>`,
    footer: h`<button type="button" class="${btn()}" data-close>Huỷ</button>
      <button type="button" class="${btn('danger')}" data-confirm>${icon(KeyRound)}Tạo khoá mới</button>`,
  })
  const ok = m.footer.querySelector('[data-confirm]')
  ok.addEventListener('click', async () => {
    m.lock(true)
    setBusy(ok, true)
    try {
      showKey(m, await api(`/admin/devices/${device.device_id}/rotate-key`, { method: 'POST' }), 'Đã tạo khoá mới')
    } catch (err) {
      render(m.body.querySelector('[data-error]'), alertBox(errorMessage(err), 'danger'))
      m.lock(false)
      setBusy(ok, false)
    }
  })
}

/** Thêm (device không có) hoặc cập nhật thiết bị; thêm xong hiện khoá kết nối đúng một lần */
function deviceDialog(device) {
  const m = openModal({
    title: device ? 'Cập nhật thiết bị ESP' : 'Thêm thiết bị ESP',
    description: 'Đặt tên dễ nhận biết và khai báo vị trí lắp đặt của thiết bị.',
    body: h`<form id="device-form" novalidate class="space-y-5 pb-2">
      <div data-form-error></div>
      <fieldset class="min-w-0 space-y-5">
        ${field('device-name', 'name', 'Tên thiết bị', true, h`<input id="device-name" name="name" maxlength="100" placeholder="ESP32-CAM · Cổng chính" class="input">`)}
        <div class="grid gap-5 sm:grid-cols-2">
          ${field('device-latitude', 'latitude', 'Vĩ độ (latitude)', true, h`<input id="device-latitude" name="latitude" inputmode="decimal" placeholder="16.054407" class="input">`, 'Từ -90 đến 90.')}
          ${field('device-longitude', 'longitude', 'Kinh độ (longitude)', true, h`<input id="device-longitude" name="longitude" inputmode="decimal" placeholder="108.202167" class="input">`, 'Từ -180 đến 180.')}
        </div>
      </fieldset>
      <div class="space-y-3">
        <p class="text-sm leading-relaxed text-muted">Đây là vị trí lắp đặt đã khai báo, không tự cập nhật khi ESP di chuyển. Chỉ dùng vị trí hiện tại khi bạn đang ở cạnh thiết bị.</p>
        <div class="flex flex-wrap gap-2"><button type="button" class="${btn('secondary', 'sm')}" data-locate>${icon(LocateFixed)}Dùng vị trí hiện tại</button><span data-map></span></div>
        <div data-locate-error></div>
      </div>
    </form>`,
    footer: h`<button type="button" class="${btn()}" data-close>Huỷ</button>
      <button type="submit" form="device-form" class="${btn('primary')}">${icon(Save)}${device ? 'Lưu thay đổi' : 'Thêm thiết bị'}</button>`,
  })
  const form = m.body.querySelector('form')
  const submit = m.footer.querySelector('[type=submit]')
  form.elements.name.value = device?.name ?? ''
  form.elements.latitude.value = device?.latitude ?? ''
  form.elements.longitude.value = device?.longitude ?? ''
  form.elements.name.focus()
  const dirty = device ? trackDirty(form, submit) : null

  const drawMap = () => {
    const v = formValues(form)
    const valid = !coordinateError(v.latitude, 'Vĩ độ', 90) && !coordinateError(v.longitude, 'Kinh độ', 180)
    render(form.querySelector('[data-map]'), valid ? mapLink(Number(v.latitude), Number(v.longitude)) : '')
  }
  form.addEventListener('input', drawMap)
  drawMap()

  const locate = form.querySelector('[data-locate]')
  locate.addEventListener('click', async () => {
    render(form.querySelector('[data-locate-error]'), '')
    m.lock(true)
    setBusy(locate, true)
    submit.disabled = true
    try {
      const pos = await currentPosition()
      form.elements.latitude.value = pos.latitude
      form.elements.longitude.value = pos.longitude
    } catch (err) {
      render(form.querySelector('[data-locate-error]'), alertBox(err.message, 'danger'))
    }
    m.lock(false)
    setBusy(locate, false)
    submit.disabled = false
    form.dispatchEvent(new Event('input'))
  })

  form.addEventListener('submit', async (e) => {
    e.preventDefault()
    const v = formValues(form)
    const ok = showFieldErrors(form, {
      name: !v.name ? 'Nhập tên thiết bị' : v.name.length > 100 ? 'Tên thiết bị tối đa 100 ký tự' : null,
      latitude: coordinateError(v.latitude, 'Vĩ độ', 90),
      longitude: coordinateError(v.longitude, 'Kinh độ', 180),
    })
    if (!ok) return
    const input = { name: v.name, latitude: Number(v.latitude), longitude: Number(v.longitude) }
    m.lock(true)
    setBusy(submit, true)
    try {
      if (device) {
        await api(`/admin/devices/${device.device_id}`, { method: 'PATCH', body: input })
        m.close()
        toast('Đã cập nhật thiết bị và vị trí')
      } else {
        // Khoá chỉ giữ trong hộp thoại này, không lưu vào đâu khác
        showKey(m, await api('/admin/devices', { method: 'POST', body: input }))
      }
      devices.load()
    } catch (err) {
      render(form.querySelector('[data-form-error]'), alertBox(errorMessage(err), 'danger'))
      m.lock(false)
      setBusy(submit, false)
      dirty?.update()
    }
  })
}

function showKey(m, created, title = 'Đã thêm thiết bị ESP') {
  m.lock(true) // phải bấm nút xác nhận đã lưu khoá mới đóng được
  render(m.dialog.querySelector('[data-title]'), title)
  render(m.dialog.querySelector('[data-description]'), `${created.name} · #${created.device_id}`)
  render(
    m.body,
    h`<div class="space-y-4 pb-2">
      ${alertBox('Lưu khoá kết nối trước khi đóng. Khoá chỉ hiển thị một lần và dùng để cấu hình ESP gửi ảnh.', 'success', title === 'Đã thêm thiết bị ESP' ? 'Thiết bị đã được đăng ký' : 'Khoá cũ đã hết hiệu lực')}
      <div data-copy-error></div>
      ${field('device-key', 'device_key', 'Khoá kết nối (device key)', false, h`<input id="device-key" readonly class="input font-mono" value="${created.device_key}">`, 'Giữ khoá riêng tư; ESP gửi khoá trong header X-Device-Key.')}
      <div class="flex flex-wrap gap-2"><button type="button" class="${btn()}" data-copy>${icon(Copy)}Sao chép khoá</button>${mapLink(created.latitude, created.longitude, created.name)}</div>
    </div>`,
  )
  render(m.footer, h`<button type="button" class="${btn('primary')}" data-done>Đã lưu khoá, hoàn tất</button>`)
  m.footer.querySelector('[data-done]').addEventListener('click', m.close)
  const keyInput = m.body.querySelector('#device-key')
  keyInput.addEventListener('focus', () => keyInput.select())
  const copy = m.body.querySelector('[data-copy]')
  copy.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(created.device_key)
      render(copy, h`${icon(Check)}Đã sao chép`)
      render(m.body.querySelector('[data-copy-error]'), '')
    } catch {
      render(m.body.querySelector('[data-copy-error]'), alertBox('Không sao chép tự động được. Bạn có thể chọn và sao chép khoá bên dưới.', 'danger'))
    }
  })
}

/** QR để người khác quét bằng app mobile và xem ảnh thiết bị này chụp. Bấm tạo (không tự gọi khi mở) vì mỗi lần tạo làm mã cũ hết hiệu lực. */
function shareDialog(device) {
  const m = openModal({
    title: 'Chia sẻ thiết bị ESP',
    description: `${device.name} · #${device.device_id}`,
    body: h`<div class="space-y-4 pb-2">
      <div data-error></div>
      <div data-qr></div>
      <p class="text-sm leading-relaxed text-muted">Người dùng mở app mobile, bấm nút quét QR giữa thanh điều hướng rồi quét mã này để xem món thiết bị chụp và nhận diện (chỉ ảnh chụp sau khi tham gia). Mã dùng được cho nhiều người trong 10 phút; tạo mã mới thì mã cũ hết hiệu lực.</p>
    </div>`,
    footer: h`<button type="button" class="${btn()}" data-close>Đóng</button><button type="button" class="${btn('primary')}" data-create>${icon(QrCode)}Tạo mã QR</button>`,
  })
  const create = m.footer.querySelector('[data-create]')
  create.addEventListener('click', async () => {
    m.lock(true)
    setBusy(create, true)
    render(m.body.querySelector('[data-error]'), '')
    try {
      const res = await api(`/devices/${device.device_id}/share`, { method: 'POST' })
      const image = await QRCode.toDataURL(res.qr_content, { width: 320, margin: 2, color: { dark: '#141a1b', light: '#f3eee0' } })
      render(
        m.body.querySelector('[data-qr]'),
        h`<div class="flex flex-col items-center gap-3">
          <img src="${image}" alt="Mã QR chia sẻ ${device.name}" class="size-64 rounded-tile border-2 border-ink">
          <p class="text-sm text-muted" aria-live="polite">Hết hạn lúc ${formatDateTime(res.expires_at)}</p>
        </div>`,
      )
      create.lastChild.textContent = 'Tạo mã mới'
    } catch (err) {
      render(m.body.querySelector('[data-error]'), alertBox(errorMessage(err), 'danger'))
    }
    m.lock(false)
    setBusy(create, false)
  })
}

document.getElementById('create').addEventListener('click', () => deviceDialog())
