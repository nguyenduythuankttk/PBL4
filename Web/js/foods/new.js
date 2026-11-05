import { api } from '../shared/api.js'
import { foodForm } from './form.js'
import { initAdmin } from '../shared/layout.js'

initAdmin('foods')

foodForm(document.getElementById('form'), {
  submitLabel: 'Tạo món',
  onCancel: () => (location.href = '/foods/'),
  async onSubmit(v) {
    const food = await api('/admin/foods', {
      method: 'POST',
      body: {
        name: v.name,
        label: v.label,
        search_key: v.search_key,
        ...(v.description ? { description: v.description } : {}),
        image_urls: v.image_urls,
        sizes: v.sizes,
      },
    })
    location.replace(`/foods/detail.html?id=${food.food_id}&created=1`)
  },
})
