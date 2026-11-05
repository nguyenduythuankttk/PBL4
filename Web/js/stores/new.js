import { api } from '../shared/api.js'
import { initAdmin } from '../shared/layout.js'
import { storeForm } from './form.js'

initAdmin('stores')

storeForm(document.getElementById('form'), {
  submitLabel: 'Tạo quán',
  onCancel: () => (location.href = '/stores/'),
  async onSubmit(v) {
    const store = await api('/admin/stores', {
      method: 'POST',
      body: {
        name: v.name,
        address: v.address,
        latitude: Number(v.latitude),
        longitude: Number(v.longitude),
        open_time: v.open_time,
        close_time: v.close_time,
        // place_id là cột unique: không gửi chuỗi rỗng, nếu không quán thứ 2 để trống sẽ bị báo trùng
        ...(v.place_id ? { place_id: v.place_id } : {}),
        ...(v.phone ? { phone: v.phone } : {}),
        ...(v.image_urls.length ? { image_urls: v.image_urls } : {}),
      },
    })
    location.replace(`/stores/detail.html?id=${store.store_id}&created=1`)
  },
})
