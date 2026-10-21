import { apiRequest, imageForm } from './client'
import type { Profile, PublicProfile, UpdateProfileInput } from './types'

export function getPublicProfile(id: string, signal?: AbortSignal) {
  return apiRequest<PublicProfile>(`/users/${encodeURIComponent(id)}`, { auth: false, signal })
}

export function deleteMe() {
  return apiRequest<void>('/users/me', { method: 'DELETE' })
}

// GET /users/me
export function getMe(signal?: AbortSignal) {
  return apiRequest<Profile>('/users/me', { signal })
}

// PATCH /users/me
export function updateMe(input: UpdateProfileInput) {
  return apiRequest<Profile>('/users/me', { method: 'PATCH', body: input })
}

// PUT /users/me/avatar (multipart): server tải lên R2 rồi lưu vào avatar_url
export function updateAvatar(file: File) {
  return apiRequest<Profile>('/users/me/avatar', { method: 'PUT', body: imageForm([file]) })
}
