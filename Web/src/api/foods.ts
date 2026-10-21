import { apiRequest, imageForm } from './client'
import type { CreateFoodInput, Food, FoodListQuery, FoodSize, ImageItem, Paginated, UpdateFoodInput } from './types'

export function listFoods(query: FoodListQuery = {}, signal?: AbortSignal) {
  return apiRequest<Paginated<Food>>('/foods', { query: { ...query }, auth: false, signal })
}

export function listSizes(signal?: AbortSignal) {
  return apiRequest<FoodSize[]>('/sizes', { auth: false, signal })
}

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

// POST /admin/foods/:id/images (multipart, 1 file): server tải lên R2 rồi lưu link
export function uploadFoodImage(id: number, file: File) {
  return apiRequest<ImageItem>(`/admin/foods/${id}/images`, { method: 'POST', body: imageForm([file]) })
}

// DELETE /admin/foods/:id/images/:image_id -> 204
export function deleteFoodImage(id: number, imageId: number) {
  return apiRequest<void>(`/admin/foods/${id}/images/${imageId}`, { method: 'DELETE' })
}
