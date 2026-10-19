import { createContext, useContext } from 'react'
import type { SessionEndReason } from '../api/session'
import type { JwtClaims } from '../lib/jwt'

export interface AuthContextValue {
  isAuthenticated: boolean
  claims: JwtClaims | null
  /** Lý do phiên vừa bị kết thúc (để trang đăng nhập hiển thị thông báo) */
  endReason: SessionEndReason | null
  login(email: string, password: string): Promise<void>
  logout(): Promise<void>
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext)
  if (!ctx) throw new Error('useAuth phải dùng bên trong <AuthProvider>')
  return ctx
}
