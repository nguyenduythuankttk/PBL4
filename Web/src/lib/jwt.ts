export interface JwtClaims {
  sub?: string
  role?: string
  /** giây kể từ epoch */
  exp?: number
  iat?: number
}

/**
 * Đọc payload của JWT (không kiểm tra chữ ký: việc đó do backend làm).
 * Frontend chỉ dùng để biết role và thời điểm hết hạn.
 */
export function decodeJwt(token: string): JwtClaims | null {
  const parts = token.split('.')
  if (parts.length !== 3) return null
  try {
    const b64 = parts[1].replace(/-/g, '+').replace(/_/g, '/')
    const padded = b64 + '='.repeat((4 - (b64.length % 4)) % 4)
    const bytes = Uint8Array.from(atob(padded), (c) => c.charCodeAt(0))
    const claims: unknown = JSON.parse(new TextDecoder().decode(bytes))
    return claims && typeof claims === 'object' ? (claims as JwtClaims) : null
  } catch {
    return null
  }
}

/** Token hết hạn hoặc sắp hết hạn trong skewSeconds giây tới */
export function isTokenExpired(token: string, skewSeconds = 15): boolean {
  const exp = decodeJwt(token)?.exp
  if (typeof exp !== 'number') return true
  return exp * 1000 <= Date.now() + skewSeconds * 1000
}
