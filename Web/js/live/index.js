import { CameraOff, CircleCheck, LoaderCircle, RotateCw, ScanEye } from 'lucide'
import { AI_ORIGIN, LIVE_VIDEO_URL, api, getLiveResult } from '../shared/api.js'
import { initAdmin } from '../shared/layout.js'
import { alertBox, badge, btn, emptyState, formatDateTime, h, icon, loadingBlock, render, showError, thumb } from '../shared/ui.js'

initAdmin('live')

const STATUS = {
  waiting: { label: 'Đang chờ hình từ camera', tone: 'neutral' },
  lost: { label: 'Mất tín hiệu camera', tone: 'danger' },
  none: { label: 'Chưa nhận diện được', tone: 'neutral' },
  confirming: { label: 'Đang xác nhận', tone: 'warning' },
  confirmed: { label: 'Đã chốt món', tone: 'success' },
}

const percent = (v) => `${(v * 100).toFixed(1)}%`

/** Thanh độ tin cậy, vạch dọc là ngưỡng (dưới ngưỡng = không nhận diện được) */
const confidenceBar = (value, threshold) => h`
  <div class="relative h-2.5 overflow-hidden rounded-full bg-subtle">
    <div class="h-full rounded-full transition-[width] duration-300 ${value >= threshold ? 'bg-primary' : 'bg-muted/50'}" style="width: ${Math.min(100, value * 100)}%"></div>
    <div class="absolute inset-y-0 w-0.5 bg-fg/60" style="left: ${threshold * 100}%" aria-hidden="true"></div>
  </div>`

// ================= video =================

const video = document.getElementById('video')
let videoState = null // 'up' | 'down' | 'failed'

function drawVideo(state, liveStatus) {
  if (state !== videoState) {
    videoState = state
    if (state === 'up') {
      // AI service bật lại thì gắn img mới để trình duyệt mở lại luồng video
      render(
        video,
        h`<img src="${LIVE_VIDEO_URL}" alt="Video trực tiếp từ camera" class="size-full object-contain">
          <!-- model chỉ nhìn ô vuông giữa khung (resize 256 rồi cắt 224): 224/256 = 87,5% cạnh ngắn -->
          <div class="pointer-events-none absolute top-1/2 left-1/2 aspect-square h-[87.5%] -translate-1/2 rounded-lg border-2 border-dashed border-white/75" aria-hidden="true"></div>
          <p class="absolute inset-x-0 bottom-0 bg-black/55 px-4 py-2 text-center text-sm text-white empty:hidden" data-overlay></p>`,
      )
      video.querySelector('img').addEventListener('error', () => drawVideo('failed'))
    } else {
      render(
        video,
        h`<div class="grid size-full place-items-center px-6 text-center text-sm text-white/80"><div class="flex flex-col items-center gap-3">
          ${icon(CameraOff, 'size-8')}<p>Không mở được video từ AI service (${AI_ORIGIN}).</p>
          ${state === 'failed' && h`<button type="button" class="${btn('secondary', 'sm')}" data-retry>${icon(RotateCw)}Thử lại</button>`}
        </div></div>`,
      )
      video.querySelector('[data-retry]')?.addEventListener('click', () => drawVideo('up'))
    }
  }
  const overlay = video.querySelector('[data-overlay]')
  if (overlay) overlay.textContent = liveStatus === 'waiting' || liveStatus === 'lost' ? STATUS[liveStatus].label : ''
}

// ================= trạng thái nhận diện =================

const statusEl = document.getElementById('status')
render(statusEl, loadingBlock('Đang kết nối AI service…'))
let live = null

function drawStatus(d) {
  const { label, tone } = STATUS[d.status]
  const shown = d.status === 'confirmed' ? d.confirmed : d.status === 'confirming' ? d.current : null
  const streak = Math.min(d.streak, d.confirm_frames)
  render(
    statusEl,
    h`<div class="space-y-5 p-5 sm:p-6">
      <div class="flex items-center justify-between gap-3">${badge(label, tone)}${d.infer_ms != null && h`<span class="text-xs text-muted tabular">${d.infer_ms} ms/lần đoán</span>`}</div>
      <div>
        <p class="font-display text-[2rem] leading-tight font-extrabold text-fg">${shown ? shown.name : 'Không phải món ăn / chưa rõ'}</p>
        ${d.current && h`<div class="mt-3 space-y-1.5">
          <div class="flex justify-between text-xs text-muted"><span>Độ tin cậy khung hiện tại</span><span class="tabular">${percent(d.current.confidence)} (ngưỡng ${percent(d.threshold)})</span></div>
          ${confidenceBar(d.current.confidence, d.threshold)}
        </div>`}
        <div class="mt-3 flex items-center gap-1.5" aria-label="Xác nhận ${streak}/${d.confirm_frames} lần">
          ${Array.from({ length: d.confirm_frames }, (_, i) => h`<span class="size-2.5 rounded-full ${i < d.streak ? 'bg-primary' : 'bg-subtle ring-1 ring-edge'}"></span>`)}
          <span class="ml-1 text-xs text-muted tabular">${streak}/${d.confirm_frames}</span>
        </div>
      </div>
      <div>
        <h3 class="mb-2 text-sm font-semibold text-fg">Top 3 khung hiện tại</h3>
        <ul class="space-y-2">${d.top3.map(
          (dish) => h`<li class="space-y-1"><div class="flex justify-between text-sm"><span>${dish.name}</span><span class="text-muted tabular">${percent(dish.confidence)}</span></div>${confidenceBar(dish.confidence, d.threshold)}</li>`,
        )}</ul>
      </div>
      ${d.confirmed && h`<p class="flex items-center gap-2 rounded-tile bg-success-soft px-3 py-2 text-sm text-success">${icon(CircleCheck)}Chốt ${d.confirmed.name} (${percent(d.confirmed.confidence)}) lúc ${d.confirmed.time}</p>`}
    </div>`,
  )
}

async function pollLive() {
  try {
    live = await getLiveResult()
    drawVideo(videoState === 'failed' ? 'failed' : 'up', live.status)
    drawStatus(live)
    render('#report-warning', live.report_to_go === false ? alertBox('AI service chưa có device key (biến môi trường PBL4_DEVICE_KEY) nên món đã chốt chưa được gửi sang hệ thống.', 'warning') : '')
    setTimeout(pollLive, 500)
  } catch (err) {
    live = null
    drawVideo('down')
    showError(statusEl, new Error(`${err.message} Lệnh: python demo_web.py --source <nguồn camera>`), () => (render(statusEl, loadingBlock('Đang kết nối AI service…')), clearTimeout(liveTimer), pollLive()), 'Chưa kết nối được AI service')
    // AI service tắt thì hỏi thưa lại, đỡ spam lỗi
    liveTimer = setTimeout(pollLive, 3000)
  }
}
let liveTimer
pollLive()

// ================= kết quả đã lưu =================

const scansEl = document.getElementById('scans')
render(scansEl, loadingBlock('Đang tải kết quả…'))

const scanRow = (scan) => {
  const [top, ...rest] = scan.results
  // recognized = false: món đầu dưới ngưỡng tin cậy, không coi là kết quả (chỉ là gợi ý)
  const guesses = scan.recognized ? rest : scan.results
  const confirmed = scan.confirmed_food_id
  const confirmedName = scan.results.find((r) => r.food_id === confirmed)?.food_name ?? `món #${confirmed}`
  return h`<li class="flex gap-4 p-4 sm:px-6">
    ${thumb(scan.image_url, 'Ảnh lúc chốt món', 'aspect-[4/3] w-28 shrink-0 rounded-tile sm:w-36')}
    <div class="min-w-0 flex-1">
      ${top && scan.recognized
        ? h`<p class="text-base font-bold text-fg"><a href="/foods/detail.html?id=${top.food_id}" class="hover:underline">${top.food_name}</a><span class="ml-2 text-sm font-medium text-primary tabular">${percent(top.confidence)}</span></p>`
        : top
          ? h`<p class="text-sm font-medium text-warning">Không nhận diện được (dưới ngưỡng ${percent(scan.threshold)})</p>`
          : h`<p class="text-sm font-medium text-warning">Không khớp món nào trong danh mục (kiểm tra label món)</p>`}
      ${guesses.length > 0 && h`<p class="mt-1 text-xs text-muted">${scan.recognized ? 'Khả năng khác' : 'Có thể là'}: ${guesses.slice(0, 3).map((r) => `${r.food_name} ${percent(r.confidence)}`).join(' · ')}</p>`}
      <div class="mt-2 flex flex-wrap items-center gap-2 text-xs text-muted">
        ${confirmed != null && (scan.recognized && top?.food_id === confirmed ? badge('Người dùng xác nhận đúng', 'success') : badge(`Người dùng sửa: ${confirmedName}`, 'warning'))}
        ${badge(scan.source === 'ESP32' ? 'Camera' : 'Tải lên', scan.source === 'ESP32' ? 'info' : 'neutral')}
        ${scan.device_id != null && h`<span>Thiết bị #${scan.device_id}</span>`}
        <span>${formatDateTime(scan.created_at)}</span>
      </div>
    </div>
  </li>`
}

let lastScans = ''
async function pollScans() {
  render('#scans-spinner', icon(LoaderCircle, 'size-4 animate-spin text-muted'))
  try {
    const data = await api('/scans', { query: { page: 1, size: 8 } })
    // chỉ vẽ lại khi có thay đổi để ảnh không nháy mỗi 3 giây
    const key = JSON.stringify(data.items)
    if (key !== lastScans) {
      lastScans = key
      render(
        scansEl,
        data.items.length
          ? h`<ul class="mt-2 divide-y divide-line">${data.items.map(scanRow)}</ul>`
          : emptyState({ icon: ScanEye, title: 'Chưa có món nào được lưu', description: 'Đặt món trước camera. Khi AI chốt món (đủ ngưỡng 6 khung liên tiếp), kết quả sẽ hiện ở đây.' }),
      )
    }
  } catch (err) {
    lastScans = ''
    showError(scansEl, err, pollScans)
  }
  render('#scans-spinner', '')
}
pollScans()
setInterval(pollScans, 3000)
