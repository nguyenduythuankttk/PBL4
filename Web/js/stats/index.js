// Thống kê (N9): GET /admin/stats/scans?from=&to= -> ô số + 3 biểu đồ (Chart.js) + bảng; nút tải zip dữ liệu phản hồi
// (GET /admin/feedback/export) để người dùng train lại model. Mỗi biểu đồ 1 chuỗi số, 1 màu SAN, có bảng số kèm theo.
import { BarController, BarElement, CategoryScale, Chart, LinearScale, Tooltip } from 'chart.js'
import { api, apiBlob, errorMessage } from '../shared/api.js'
import { initAdmin } from '../shared/layout.js'
import { emptyState, h, loadingBlock, render, setBusy, showError, toast } from '../shared/ui.js'

Chart.register(BarController, BarElement, CategoryScale, LinearScale, Tooltip)
Chart.defaults.font.family = "'Roboto Condensed', ui-sans-serif, system-ui, sans-serif"
Chart.defaults.color = '#141a1b'

initAdmin('stats')

const MOSS = '#3f6150'
const MOSS_LIGHT = 'rgba(63, 97, 80, 0.38)' // cùng hue, nhạt hơn: khoảng dưới ngưỡng ("Chưa rõ")
const GRID = 'rgba(20, 26, 27, 0.10)'
const form = document.getElementById('range')
const out = document.getElementById('stats')
const charts = []
const pct = (v) => `${Math.round(v * 1000) / 10}%`
const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

// khoảng ngày giữ trên URL; mặc định 30 ngày gần nhất
const params = new URLSearchParams(location.search)
const today = new Date()
form.elements.to.value = params.get('to') ?? iso(today)
form.elements.from.value = params.get('from') ?? iso(new Date(today.getFullYear(), today.getMonth(), today.getDate() - 29))
const range = () => ({ from: form.elements.from.value, to: form.elements.to.value })

form.addEventListener('submit', (e) => {
  e.preventDefault()
  history.replaceState(null, '', `?${new URLSearchParams(range())}`)
  load()
})

form.querySelector('[data-export]').addEventListener('click', async (e) => {
  const button = e.currentTarget
  setBusy(button, true)
  try {
    const blob = await apiBlob('/admin/feedback/export', { query: { ...range(), max_confidence: form.elements.max_confidence.value } })
    const a = Object.assign(document.createElement('a'), { href: URL.createObjectURL(blob), download: `phan-hoi-ai_${range().from}_${range().to}.zip` })
    a.click()
    URL.revokeObjectURL(a.href)
    toast('Đã tải dữ liệu phản hồi')
  } catch (err) {
    toast(errorMessage(err), 'danger')
  }
  setBusy(button, false)
})

const tile = (label, value, sub = '') => h`
  <div class="card p-4 sm:p-5">
    <p class="text-sm text-muted">${label}</p>
    <p class="mt-1 font-display text-3xl font-bold tabular text-fg">${value}</p>
    ${sub && h`<p class="mt-1 text-xs text-muted">${sub}</p>`}
  </div>`

const section = (title, desc, key) => h`
  <section class="card p-5 sm:p-6">
    <h2 class="text-[1.375rem] leading-tight text-fg">${title}</h2>
    ${desc && h`<p class="mt-1 text-sm text-muted">${desc}</p>`}
    <div class="relative mt-4 h-64"><canvas data-chart="${key}" role="img" aria-label="${title}"></canvas></div>
    <details class="mt-3 text-sm"><summary class="cursor-pointer text-muted">Xem bảng số</summary><div data-table="${key}"></div></details>
  </section>`

const table = (rows, head) => h`<table class="mt-2 w-full text-left tabular">
  <thead><tr>${head.map((c) => h`<th class="border-b border-line py-1.5 pr-4 font-semibold">${c}</th>`)}</tr></thead>
  <tbody>${rows.map((r) => h`<tr>${r.map((c) => h`<td class="border-b border-line py-1.5 pr-4">${c}</td>`)}</tr>`)}</tbody></table>`

function bar(key, labels, data, { colors = MOSS, horizontal = false, unit = 'lượt' } = {}) {
  const canvas = out.querySelector(`[data-chart="${key}"]`)
  charts.push(
    new Chart(canvas, {
      type: 'bar',
      data: { labels, datasets: [{ data, backgroundColor: colors, borderRadius: 4, borderSkipped: 'start', maxBarThickness: 36 }] },
      options: {
        indexAxis: horizontal ? 'y' : 'x',
        maintainAspectRatio: false,
        animation: false,
        plugins: { legend: { display: false }, tooltip: { callbacks: { label: (c) => `${c.formattedValue} ${unit}` } } },
        scales: {
          [horizontal ? 'x' : 'y']: { beginAtZero: true, ticks: { precision: 0 }, grid: { color: GRID }, border: { display: false } },
          [horizontal ? 'y' : 'x']: { grid: { display: false } },
        },
      },
    }),
  )
}

async function load() {
  charts.splice(0).forEach((c) => c.destroy())
  render(out, loadingBlock('Đang tính số liệu…'))
  let st
  try {
    st = await api('/admin/stats/scans', { query: range() })
  } catch (err) {
    return showError(out, err, load)
  }
  if (!st.total) return render(out, h`<section class="card">${emptyState({ art: 'bowl', title: 'Chưa có lượt quét nào', description: 'Chọn khoảng ngày khác.' })}</section>`)

  const sources = Object.entries(st.by_source).sort((a, b) => b[1] - a[1])
  render(
    out,
    h`<div class="mb-6 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        ${tile('Tổng lượt quét', st.total, sources.map(([s, n]) => `${s} ${n}`).join(' · '))}
        ${tile('Nhận diện được', pct(st.recognized_rate), `${st.recognized} lượt · ${st.not_recognized} "Chưa rõ" (ngưỡng ${st.threshold})`)}
        ${tile('Báo sai món', st.correction_rate == null ? '—' : pct(st.correction_rate), `${st.corrections.reduce((n, c) => n + c.count, 0)} / ${st.confirmed} lượt đã xác nhận`)}
        ${tile('Bấm Quét → chốt món', st.duration ? `${st.duration.median_s} s` : '—', st.duration ? `trung vị · trung bình ${st.duration.mean_s} s · ${st.duration.count} lượt` : 'chưa có lượt nào ghi lúc bấm Quét')}
      </div>
      <div class="grid gap-6 lg:grid-cols-2">
        <div class="lg:col-span-2">${section('Lượt quét theo ngày', `${st.from} → ${st.to}`, 'day')}</div>
        ${section('Độ tin cậy của món hạng 1', `Cột nhạt: dưới ngưỡng ${st.threshold}, app hiện "Chưa rõ"`, 'conf')}
        ${section('Top 10 món', 'Món đã xác nhận; chưa xác nhận thì món hạng 1 khi nhận diện được', 'top')}
      </div>
      <section class="card mt-6 p-5 sm:p-6">
        <h2 class="text-[1.375rem] leading-tight text-fg">Cặp báo sai món</h2>
        <p class="mt-1 text-sm text-muted">AI đoán món này, người dùng chọn món khác (POST /scans/:id/confirm). Dữ liệu để train lại model.</p>
        ${st.corrections.length
          ? table(st.corrections.map((c) => [c.predicted.name, c.actual.name, c.count]), ['AI đoán', 'Người dùng chọn', 'Số lần'])
          : h`<p class="mt-3 text-sm text-muted">Chưa có lần báo sai nào trong khoảng này.</p>`}
      </section>`,
  )
  const confLabels = st.confidence_histogram.map((b) => `${b.from.toFixed(1)}–${b.to.toFixed(1)}`)
  bar('day', st.by_day.map((d) => d.date.slice(5).split('-').reverse().join('/')), st.by_day.map((d) => d.count))
  bar('conf', confLabels, st.confidence_histogram.map((b) => b.count), { colors: st.confidence_histogram.map((b) => (b.to <= st.threshold + 1e-9 ? MOSS_LIGHT : MOSS)) })
  bar('top', st.top_foods.map((f) => f.name), st.top_foods.map((f) => f.count), { horizontal: true })
  render(out.querySelector('[data-table="day"]'), table(st.by_day.map((d) => [d.date, d.count]), ['Ngày', 'Lượt']))
  render(out.querySelector('[data-table="conf"]'), table(st.confidence_histogram.map((b, i) => [confLabels[i], b.count]), ['Độ tin cậy', 'Lượt']))
  render(out.querySelector('[data-table="top"]'), table(st.top_foods.map((f) => [f.name, f.count]), ['Món', 'Lượt']))
}

load()
