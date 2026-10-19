import { useQueryClient } from '@tanstack/react-query'
import { useCallback, useEffect, useMemo, useState, useSyncExternalStore, type ReactNode } from 'react'
import * as authApi from '../api/auth'
import { revokeRefreshToken } from '../api/client'
import { ApiError } from '../api/errors'
import {
  clearSession,
  getSessionSnapshot,
  isAdminToken,
  onSessionEnd,
  readSession,
  sessionFromTokens,
  subscribeSession,
  writeSession,
  type SessionEndReason,
} from '../api/session'
import type { TokenResponse } from '../api/types'
import { decodeJwt } from '../lib/jwt'
import { AuthContext, type AuthContextValue } from './AuthContext'

const NOT_ADMIN_MESSAGE = 'Tài khoản này không có quyền quản trị. Vui lòng đăng nhập bằng tài khoản admin.'

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const session = useSyncExternalStore(subscribeSession, getSessionSnapshot, getSessionSnapshot)
  const [endReason, setEndReason] = useState<SessionEndReason | null>(null)

  const claims = useMemo(() => (session ? decodeJwt(session.accessToken) : null), [session])
  const isAuthenticated = !!session && claims?.role === 'admin'

  // client.ts báo phiên kết thúc (refresh thất bại / mất quyền admin)
  useEffect(
    () =>
      onSessionEnd((reason) => {
        setEndReason(reason)
        queryClient.clear()
      }),
    [queryClient],
  )

  const acceptTokens = useCallback(
    async (tokens: TokenResponse) => {
      const next = sessionFromTokens(tokens)
      if (!isAdminToken(next.accessToken)) {
        // không giữ phiên của tài khoản thường: thu hồi luôn refresh token vừa cấp
        await revokeRefreshToken(next.refreshToken)
        throw new ApiError(403, NOT_ADMIN_MESSAGE, 'not_admin')
      }
      queryClient.clear()
      setEndReason(null)
      writeSession(next)
    },
    [queryClient],
  )

  const login = useCallback(
    async (email: string, password: string) => acceptTokens(await authApi.login(email, password)),
    [acceptTokens],
  )

  const logout = useCallback(async () => {
    const current = readSession()
    clearSession() // cập nhật giao diện ngay, không chờ mạng
    setEndReason(null)
    queryClient.clear()
    if (current) await revokeRefreshToken(current.refreshToken)
  }, [queryClient])

  const value = useMemo<AuthContextValue>(
    () => ({ isAuthenticated, claims, endReason, login, logout }),
    [isAuthenticated, claims, endReason, login, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
