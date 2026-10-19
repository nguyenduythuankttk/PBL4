import { apiRequest } from './client'
import type { TokenResponse } from './types'

// POST /auth/login
export function login(email: string, password: string) {
  return apiRequest<TokenResponse>('/auth/login', { method: 'POST', body: { email, password }, auth: false })
}

// POST /auth/logout: thu hồi refresh token -> 204
export function logout(refreshToken: string) {
  return apiRequest<void>('/auth/logout', { method: 'POST', body: { refresh_token: refreshToken }, auth: false })
}
