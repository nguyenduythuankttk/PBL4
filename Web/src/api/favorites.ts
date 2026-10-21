import { apiRequest } from './client'
import type { Favorite, PageQuery, Paginated, TargetKind } from './types'

const path = (kind: TargetKind) => `/users/me/favorites/${kind}`

export function listFavorites(kind: TargetKind, query: PageQuery = {}, signal?: AbortSignal) {
  return apiRequest<Paginated<Favorite>>(path(kind), { query: { ...query }, signal })
}

export function getFavorite(kind: TargetKind, id: number, signal?: AbortSignal) {
  return apiRequest<Favorite>(`${path(kind)}/${id}`, { signal })
}

export function createFavorite(kind: TargetKind, id: number) {
  return apiRequest<Favorite>(path(kind), {
    method: 'POST',
    body: kind === 'foods' ? { food_id: id } : { store_id: id },
  })
}

export function saveFavorite(kind: TargetKind, id: number) {
  return apiRequest<Favorite>(`${path(kind)}/${id}`, { method: 'PUT' })
}

export function deleteFavorite(kind: TargetKind, id: number) {
  return apiRequest<void>(`${path(kind)}/${id}`, { method: 'DELETE' })
}
