// Tạo quán demo tại chỗ (N6-W6): lấy vị trí của trình duyệt -> tạo "Quán demo PBL4" đúng toạ độ (có rồi thì chỉ
// cập nhật toạ độ, không tạo trùng) -> gắn vài món -> chọn sẵn quán đó ở trang in QR (W5).
// Dùng khi đứng tại phòng bảo vệ: app check-in được trong bán kính 100 m quanh toạ độ này.
// navigator.geolocation chỉ chạy trên https hoặc localhost.
import { MapPin } from 'lucide'
import { api, errorMessage, isApiError } from '../shared/api.js'
import { btn, currentPosition, h, icon, setBusy, toast } from '../shared/ui.js'

const NAME = 'Quán demo PBL4'
// món trong 30 lớp AI (label) + giá; món DB chưa có thì bỏ qua
const DEMO_FOODS = [
  ['pho', 45000],
  ['banh_mi', 25000],
  ['mi_quang', 40000],
  ['bun_bo_hue', 45000],
  ['com_tam', 40000],
]

export function demoStoreButton(container, onReady) {
  container.insertAdjacentHTML('afterbegin', String(h`<button type="button" class="${btn()}" data-demo>${icon(MapPin)}Tạo quán demo tại đây</button>`))
  const button = container.querySelector('[data-demo]')
  button.addEventListener('click', async () => {
    setBusy(button, true)
    try {
      const pos = await currentPosition()
      const coords = { latitude: Number(pos.latitude), longitude: Number(pos.longitude) }
      const { items } = await api('/stores', { query: { q: NAME, size: 30 }, auth: false })
      const found = items.find((s) => s.name === NAME)
      const store = found
        ? await api(`/admin/stores/${found.store_id}`, { method: 'PATCH', body: coords })
        : await api('/admin/stores', {
            method: 'POST',
            body: { name: NAME, address: 'Phòng bảo vệ đồ án PBL4 (toạ độ lấy từ trình duyệt)', open_time: '00:00', close_time: '23:59', ...coords },
          })
      const added = await addFoods(store.store_id)
      toast(`${found ? 'Đã cập nhật toạ độ' : 'Đã tạo'} ${NAME} (${pos.latitude}, ${pos.longitude})${added ? `, gắn thêm ${added} món` : ''}`)
      await onReady(store)
    } catch (err) {
      toast(errorMessage(err), 'danger')
    }
    setBusy(button, false)
  })
}

async function addFoods(storeId) {
  const { items: foods } = await api('/foods', { query: { size: 30 }, auth: false })
  let added = 0
  for (const [label, price] of DEMO_FOODS) {
    const food = foods.find((f) => f.label === label)
    if (!food) continue
    try {
      await api(`/admin/stores/${storeId}/menu`, { method: 'POST', body: { food_id: food.food_id, size: food.sizes?.[0] ?? 'M', price } })
      added++
    } catch (err) {
      if (!isApiError(err, 409)) throw err // 409: món đã có trong menu quán
    }
  }
  return added
}
