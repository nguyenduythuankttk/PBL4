import { apiRequest } from './client'
import type { CreateFoodInput, Food, ImageItem, UpdateFoodInput } from './types'

// GET /foods/:id (công khai)
export function getFood(id: number, signal?: AbortSignal) {
  return apiRequest<Food>(`/foods/${id}`, { auth: false, signal })
}

// POST /admin/foods
export function createFood(input: CreateFoodInput) {
  return apiRequest<Food>('/admin/foods', { method: 'POST', body: input })
}

// PATCH /admin/foods/:id
export function updateFood(id: number, input: UpdateFoodInput) {
  return apiRequest<Food>(`/admin/foods/${id}`, { method: 'PATCH', body: input })
}

// DELETE /admin/foods/:id -> 204, ảnh của món bị xoá theo
export function deleteFood(id: number) {
  return apiRequest<void>(`/admin/foods/${id}`, { method: 'DELETE' })
}

// GET /foods/:id/images (công khai), ảnh bìa đứng đầu
export function listFoodImages(id: number, signal?: AbortSignal) {
  return apiRequest<ImageItem[]>(`/foods/${id}/images`, { auth: false, signal })
}

// POST /admin/foods/:id/images
export function addFoodImage(id: number, url: string) {
  return apiRequest<ImageItem>(`/admin/foods/${id}/images`, { method: 'POST', body: { url } })
}

// DELETE /admin/foods/:id/images/:image_id -> 204
export function deleteFoodImage(id: number, imageId: number) {
  return apiRequest<void>(`/admin/foods/${id}/images/${imageId}`, { method: 'DELETE' })
}
