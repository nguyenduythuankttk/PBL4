import { apiRequest } from './client'
import type { CreateMenuItemInput, MenuItem, MenuSize, UpdateMenuItemInput } from './types'

// khoá chính của 1 dòng menu gồm (quán, món, size)
const itemPath = (storeId: number, foodId: number, size: MenuSize) =>
  `/stores/${storeId}/menu/${foodId}/${encodeURIComponent(size)}`

// GET /stores/:id/menu (công khai, không phân trang)
export function listMenu(storeId: number, signal?: AbortSignal) {
  return apiRequest<MenuItem[]>(`/stores/${storeId}/menu`, { auth: false, signal })
}

// GET /stores/:id/menu/:food_id/:size (công khai)
export function getMenuItem(storeId: number, foodId: number, size: MenuSize, signal?: AbortSignal) {
  return apiRequest<MenuItem>(itemPath(storeId, foodId, size), { auth: false, signal })
}

// POST /admin/stores/:id/menu
export function createMenuItem(storeId: number, input: CreateMenuItemInput) {
  return apiRequest<MenuItem>(`/admin/stores/${storeId}/menu`, { method: 'POST', body: input })
}

// PATCH /admin/stores/:id/menu/:food_id/:size
export function updateMenuItem(storeId: number, foodId: number, size: MenuSize, input: UpdateMenuItemInput) {
  return apiRequest<MenuItem>(`/admin${itemPath(storeId, foodId, size)}`, { method: 'PATCH', body: input })
}

// DELETE /admin/stores/:id/menu/:food_id/:size -> 204
export function deleteMenuItem(storeId: number, foodId: number, size: MenuSize) {
  return apiRequest<void>(`/admin${itemPath(storeId, foodId, size)}`, { method: 'DELETE' })
}
