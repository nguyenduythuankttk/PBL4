import { apiRequest } from './client'
import type { FoodListQuery, Paginated, SearchHistory } from './types'

const path = '/users/me/search-history'

export function listHistory(query: FoodListQuery = {}, signal?: AbortSignal) {
  return apiRequest<Paginated<SearchHistory>>(path, { query: { ...query }, signal })
}

export function getHistory(id: number, signal?: AbortSignal) {
  return apiRequest<SearchHistory>(`${path}/${id}`, { signal })
}

export function createHistory(keyword: string) {
  return apiRequest<SearchHistory>(path, { method: 'POST', body: { keyword } })
}

export function updateHistory(id: number, keyword: string) {
  return apiRequest<SearchHistory>(`${path}/${id}`, { method: 'PATCH', body: { keyword } })
}

export function deleteHistory(id: number) {
  return apiRequest<void>(`${path}/${id}`, { method: 'DELETE' })
}

export function clearHistory() {
  return apiRequest<void>(path, { method: 'DELETE' })
}
