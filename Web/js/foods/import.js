// Nút "Nhập từ file" (N4-W3): chọn i18n/build/foods_import.json -> POST /admin/foods/import (upsert theo label),
// hiện số món tạo mới / cập nhật / giữ nguyên và các dòng cần làm thêm (món mới chưa có ảnh).
import { api, errorMessage } from '../shared/api.js'
import { alertBox, btn, h, openModal, render, setBusy } from '../shared/ui.js'

export function importButton(button, onDone) {
  const file = Object.assign(document.createElement('input'), { type: 'file', accept: 'application/json,.json', hidden: true })
  button.after(file)
  button.addEventListener('click', () => file.click())
  file.addEventListener('change', async () => {
    const picked = file.files[0]
    file.value = '' // chọn lại cùng file vẫn chạy
    if (!picked) return
    setBusy(button, true)
    let body = null
    let result = null
    let error = null
    try {
      body = JSON.parse(await picked.text())
    } catch {
      error = 'File phải là JSON dạng mảng món (i18n/build/foods_import.json).'
    }
    if (body && !Array.isArray(body)) error = 'File phải là JSON dạng mảng món (i18n/build/foods_import.json).'
    if (!error) {
      try {
        result = await api('/admin/foods/import', { method: 'POST', body })
      } catch (err) {
        // file sai 1 món: server trả index + label của món đó, không ghi gì
        const at = Number.isInteger(err.body?.index) ? `(món thứ ${err.body.index + 1}: ${err.body.label || '?'})` : ''
        error = `${errorMessage(err)} ${at}`.trim()
      }
    }
    setBusy(button, false)
    showResult(picked.name, result, error)
    if (result) onDone?.()
  })
}

function showResult(name, result, error) {
  const m = openModal({
    title: 'Nhập món từ file',
    description: name,
    footer: h`<button type="button" class="${btn('primary')}" data-close>${'Đóng'}</button>`,
  })
  if (error) return render(m.body, alertBox(error, 'danger', 'Chưa nhập gì: file có món sai'))
  render(
    m.body,
    h`<dl class="grid grid-cols-3 gap-3 text-center">
      ${[
        ['created', 'Tạo mới'],
        ['updated', 'Cập nhật'],
        ['skipped', 'Giữ nguyên'],
      ].map(([k, label]) => h`<div class="rounded-tile border-2 border-ink p-3"><dt class="text-xs text-muted">${label}</dt><dd class="font-display text-3xl tabular">${result[k]}</dd></div>`)}
    </dl>
    ${result.errors.length > 0 &&
    h`<div class="mt-4">${alertBox(
      h`<ul class="list-disc space-y-1 pl-5">${result.errors.map((e) => h`<li><code class="font-mono">${e.label}</code>: ${e.error === 'food has no image' ? 'món mới chưa có ảnh, hãy thêm ảnh ở trang chi tiết món' : e.error}</li>`)}</ul>`,
      'warning',
      'Cần làm thêm',
    )}</div>`}`,
  )
}
