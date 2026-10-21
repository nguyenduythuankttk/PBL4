import { apiRequest, imageForm } from './client'
import type { CreateStoreInput, Paginated, ImageItem, Store, StoreListQuery, StoreSuggestion, UpdateStoreInput } from './types'

// GET /stores?q=&page=&size= (công khai). q tìm theo tên hoặc địa chỉ
export function listStores(query: StoreListQuery, signal?: AbortSignal) {
  return apiRequest<Paginated<Store>>('/stores', { query: { ...query }, auth: false, signal })
}

// GET /stores/:id (công khai)
export function getStore(id: number, signal?: AbortSignal) {
  return apiRequest<Store>(`/stores/${id}`, { auth: false, signal })
}

// POST /admin/stores
export function createStore(input: CreateStoreInput) {
  return apiRequest<Store>('/admin/stores', { method: 'POST', body: input })
}

// PATCH /admin/stores/:id
export function updateStore(id: number, input: UpdateStoreInput) {
  return apiRequest<Store>(`/admin/stores/${id}`, { method: 'PATCH', body: input })
}

// DELETE /admin/stores/:id -> 204, ảnh của quán bị xoá theo
export function deleteStore(id: number) {
  return apiRequest<void>(`/admin/stores/${id}`, { method: 'DELETE' })
}

// GET /stores/:id/images (công khai), ảnh bìa đứng đầu
export function listStoreImages(id: number, signal?: AbortSignal) {
  return apiRequest<ImageItem[]>(`/stores/${id}/images`, { auth: false, signal })
}

// POST /admin/stores/:id/images (multipart, tối đa 10 file): server tải lên R2 rồi lưu link
export function uploadStoreImages(id: number, files: File[]) {
  return apiRequest<ImageItem[]>(`/admin/stores/${id}/images`, { method: 'POST', body: imageForm(files) })
}

// DELETE /admin/stores/:id/images/:image_id -> 204
export function deleteStoreImage(id: number, imageId: number) {
  return apiRequest<void>(`/admin/stores/${id}/images/${imageId}`, { method: 'DELETE' })
}

// GET /admin/store-suggestions: đề nghị quán của người dùng, cũ nhất trước
export function listStoreSuggestions(signal?: AbortSignal) {
  return apiRequest<StoreSuggestion[]>('/admin/store-suggestions', { signal })
}

// POST /admin/store-suggestions/:id/approve -> quán vừa tạo
export function approveStoreSuggestion(id: number) {
  return apiRequest<Store>(`/admin/store-suggestions/${id}/approve`, { method: 'POST' })
}

// DELETE /admin/store-suggestions/:id -> 204
export function rejectStoreSuggestion(id: number) {
  return apiRequest<void>(`/admin/store-suggestions/${id}`, { method: 'DELETE' })
}
