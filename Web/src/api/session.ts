import { decodeJwt } from '../lib/jwt'
import { createLocalStore } from '../lib/localStore'
import type { TokenResponse } from './types'

/**
 * Lưu cặp token của phiên đăng nhập.
 * Backend trả token trong body JSON (không dùng cookie) nên lưu ở localStorage
 * để giữ phiên khi tải lại trang và dùng chung giữa các tab.
 */
export interface Session {
  accessToken: string
  refreshToken: string
}

/** expired: hết phiên / refresh token bị thu hồi; forbidden: tài khoản không (còn) là admin */
export type SessionEndReason = 'expired' | 'forbidden'

const store = createLocalStore<Session | null>('pbl4.admin.session', null, (v) => {
  const s = v as Partial<Session> | null
  return typeof s?.accessToken === 'string' && typeof s.refreshToken === 'string'
    ? { accessToken: s.accessToken, refreshToken: s.refreshToken }
    : null
})
const endListeners = new Set<(reason: SessionEndReason) => void>()

export function isAdminToken(accessToken: string): boolean {
  return decodeJwt(accessToken)?.role === 'admin'
}

/** Đọc lại từ localStorage: tab khác có thể vừa gia hạn hoặc đăng xuất */
export const readSession = store.reload
export const writeSession = (s: Session) => store.set(s)
export const clearSession = () => store.set(null)
// dùng cho useSyncExternalStore
export const subscribeSession = store.subscribe
export const getSessionSnapshot = store.get

/** Kết thúc phiên do lỗi xác thực (khác với người dùng chủ động đăng xuất) */
export function endSession(reason: SessionEndReason) {
  clearSession()
  endListeners.forEach((l) => l(reason))
}

export function sessionFromTokens(res: TokenResponse): Session {
  return { accessToken: res.access_token, refreshToken: res.refresh_token }
}

export function onSessionEnd(listener: (reason: SessionEndReason) => void) {
  endListeners.add(listener)
  return () => {
    endListeners.delete(listener)
  }
}

// Khởi tạo: bỏ phiên cũ không phải admin (vd token còn sót lại sau khi bị hạ quyền)
const initial = store.get()
if (initial && !isAdminToken(initial.accessToken)) clearSession()
