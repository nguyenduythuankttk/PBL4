import { apiRequest } from './client'
import type { Profile, UpdateProfileInput } from './types'

// GET /users/me
export function getMe(signal?: AbortSignal) {
  return apiRequest<Profile>('/users/me', { signal })
}

// PATCH /users/me
export function updateMe(input: UpdateProfileInput) {
  return apiRequest<Profile>('/users/me', { method: 'PATCH', body: input })
}
