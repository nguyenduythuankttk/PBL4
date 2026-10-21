import { apiRequest } from './client'
import type { CreateReviewInput, PageQuery, Paginated, Review, TargetKind } from './types'

const path = (kind: TargetKind, id: number) => `/${kind}/${id}/reviews`

export function listReviews(kind: TargetKind, id: number, query: PageQuery = {}, signal?: AbortSignal) {
  return apiRequest<Paginated<Review>>(path(kind, id), { query: { ...query }, auth: false, signal })
}

export function getReview(kind: TargetKind, id: number, reviewId: number, signal?: AbortSignal) {
  return apiRequest<Review>(`${path(kind, id)}/${reviewId}`, { auth: false, signal })
}

export function createReview(kind: TargetKind, id: number, input: CreateReviewInput) {
  return apiRequest<Review>(path(kind, id), { method: 'POST', body: input })
}

export function updateReview(kind: TargetKind, id: number, reviewId: number, input: Partial<CreateReviewInput>) {
  return apiRequest<Review>(`${path(kind, id)}/${reviewId}`, { method: 'PATCH', body: input })
}

export function deleteReview(kind: TargetKind, id: number, reviewId: number) {
  return apiRequest<void>(`${path(kind, id)}/${reviewId}`, { method: 'DELETE' })
}
