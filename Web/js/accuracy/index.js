import { ChartColumn, MessageCircleQuestion } from 'lucide'
import { api } from '../shared/api.js'
import { initAdmin } from '../shared/layout.js'
import { badge, emptyState, h, loadingBlock, render, showError } from '../shared/ui.js'

initAdmin('accuracy')

const content = document.getElementById('content')
const source = document.getElementById('source')
const reload = document.getElementById('reload')

const percent = (v) => `${Math.round(v * 100)}%`
/** a/b dạng "80% (8/10)", chưa có mẫu thì "—" */
const rate = (a, b) => (b > 0 ? `${percent(a / b)} (${a}/${b})` : '—')

// < 70% là món AI hay sai, cần thêm ảnh huấn luyện
const bar = (v) => h`
  <div class="h-2 w-16 shrink-0 overflow-hidden rounded-full bg-subtle" aria-hidden="true">
    <div class="h-full rounded-full ${v >= 0.9 ? 'bg-success' : v >= 0.7 ? 'bg-primary' : 'bg-warning'}" style="width: ${Math.round(v * 100)}%"></div>
  </div>`

const stat = (label, value, sub) => h`
  <div class="flex min-w-0 flex-col bg-surface px-5 py-5 sm:px-6">
    <p class="text-[13px] font-medium text-muted">${label}</p>
    <p class="mt-2.5 font-display text-[1.9rem] leading-none font-extrabold tracking-[-0.015em] text-fg tabular sm:text-[2.15rem]">${value}</p>
    <p class="mt-2 text-xs leading-relaxed text-muted">${sub}</p>
  </div>`

/** AI nói "món này" với độ tin cậy trung bình cao hơn hẳn tỉ lệ đúng thực tế: AI tự tin quá mức */
const calibration = (d) => {
  if (!d.predicted) return '—'
  const precision = d.correct / d.predicted
  return h`<span class="tabular">${percent(d.avg_confidence)}</span>
    ${d.predicted >= 3 && d.avg_confidence - precision > 0.15 ? badge('Tự tin quá mức', 'warning', 'ml-1.5') : ''}`
}

const dishRow = (d) => {
  const recall = d.confirmed ? d.correct / d.confirmed : null
  return h`<tr class="transition-colors duration-200 hover:bg-subtle/45">
    <td class="w-full max-w-0 min-w-32 px-4 py-3"><a href="/foods/detail.html?id=${d.food_id}" class="truncate font-display text-base font-bold text-fg hover:underline">${d.food_name || `Món #${d.food_id}`}</a></td>
    <td class="px-4 py-3 whitespace-nowrap">
      ${recall == null
        ? h`<span class="text-muted">Chưa có xác nhận</span>`
        : h`<div class="flex items-center gap-3">${bar(recall)}<span class="tabular">${rate(d.correct, d.confirmed)}</span></div>`}
    </td>
    <td class="px-4 py-3 whitespace-nowrap tabular">${rate(d.correct, d.predicted)}</td>
    <td class="px-4 py-3 whitespace-nowrap">${calibration(d)}</td>
    <td class="px-4 py-3 text-right whitespace-nowrap tabular">${d.pending || '—'}</td>
  </tr>`
}

function draw(a) {
  if (!a.total) {
    return render(content, h`<section class="card">${emptyState({ icon: ChartColumn, title: 'Chưa có lượt nhận diện nào', description: 'Đặt món trước camera (hoặc tải ảnh lên trên app). Mỗi món AI chốt sẽ được tính ở đây khi người dùng xác nhận.' })}</section>`)
  }
  render(
    content,
    h`<section class="card overflow-hidden">
      <div class="grid gap-px bg-line sm:grid-cols-3">
        ${stat('Độ chính xác chung', a.confirmed ? percent(a.correct / a.confirmed) : '—', `AI đúng ${a.correct} trên ${a.confirmed} lượt người dùng xác nhận`)}
        ${stat('Đã có phản hồi', percent(a.confirmed / a.total), `${a.confirmed} trên ${a.total} lần nhận diện được người dùng xác nhận`)}
        ${stat('Ngưỡng tin cậy', percent(a.threshold), 'Món AI đoán dưới mức này hiện là "không nhận diện được"')}
      </div>
    </section>

    <section class="card mt-6">
      <div class="px-5 pt-5 sm:px-6 sm:pt-6">
        <h2 class="text-[17px] leading-snug font-bold text-fg">Theo từng món</h2>
        <p class="mt-1 text-sm leading-relaxed text-muted">Độ chính xác: trong các ảnh người dùng xác nhận là món này, AI đoán đúng bao nhiêu. Khi AI nói món này: AI nói ra món này thì đúng bao nhiêu lần, so với độ tin cậy trung bình AI tự báo (cao hơn hẳn là AI tự tin quá mức).</p>
      </div>
      ${a.confirmed === 0 && h`<div class="px-5 pt-4 sm:px-6">${emptyState({ icon: MessageCircleQuestion, title: 'Chưa có người dùng xác nhận', description: 'Trên app, mục Camera nhận diện: bấm Đúng hoặc "Sai, chọn món khác" cho từng kết quả.', cls: 'py-8' })}</div>`}
      <div class="mt-3 overflow-x-auto">
        <table class="w-full text-left text-sm [&_td:first-child]:pl-6 [&_td:last-child]:pr-6 [&_th:first-child]:pl-6 [&_th:last-child]:pr-6">
          <thead class="border-b border-line text-[13px] whitespace-nowrap text-muted">
            <tr>
              <th scope="col" class="px-4 py-3 font-medium">Món</th>
              <th scope="col" class="px-4 py-3 font-medium">Độ chính xác</th>
              <th scope="col" class="px-4 py-3 font-medium">Khi AI nói món này</th>
              <th scope="col" class="px-4 py-3 font-medium">AI tự tin (TB)</th>
              <th scope="col" class="px-4 py-3 text-right font-medium">Chờ xác nhận</th>
            </tr>
          </thead>
          <tbody class="divide-y divide-line">${a.dishes.map(dishRow)}</tbody>
        </table>
      </div>
    </section>

    ${a.confusions.length > 0 && h`<section class="card mt-6">
      <div class="px-5 pt-5 sm:px-6 sm:pt-6">
        <h2 class="text-[17px] leading-snug font-bold text-fg">AI hay nhầm</h2>
        <p class="mt-1 text-sm leading-relaxed text-muted">Người dùng sửa lại kết quả của AI, nhiều lần nhất trước.</p>
      </div>
      <ul class="mt-2 divide-y divide-line">${a.confusions.map(
        (c) => h`<li class="flex items-center justify-between gap-4 px-5 py-3 sm:px-6">
          <p class="min-w-0 text-sm"><span class="font-semibold text-fg">${c.truth_food_name}</span> <span class="text-muted">bị AI đoán là</span> <span class="font-semibold text-fg">${c.predicted_food_id == null ? 'không món nào trong danh mục' : c.predicted_food_name}</span></p>
          <span class="shrink-0 text-sm text-muted tabular">${c.count} lần</span>
        </li>`,
      )}</ul>
    </section>`}`,
  )
}

async function load() {
  render(content, h`<section class="card">${loadingBlock('Đang tính độ chính xác…')}</section>`)
  reload.disabled = true
  try {
    draw(await api('/admin/scans/accuracy', { query: { source: source.value || undefined } }))
  } catch (err) {
    render(content, h`<section class="card" data-error></section>`)
    showError(content.querySelector('[data-error]'), err, load)
  }
  reload.disabled = false
}

source.addEventListener('change', load)
reload.addEventListener('click', load)
load()
