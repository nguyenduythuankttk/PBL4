import { env } from '../config/env'
import { isTokenExpired } from '../lib/jwt'
import { ApiError, toApiError } from './errors'
import {
  endSession,
  isAdminToken,
  readSession,
  sessionFromTokens,
  writeSession,
  type Session,
} from './session'
import type { TokenResponse } from './types'

type QueryValue = string | number | boolean | null | undefined

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  query?: Record<string, QueryValue>
  /** Gửi access token và tự gia hạn khi hết hạn. Mặc định true */
  auth?: boolean
  /** Đường dẫn tính từ gốc server (vd /health) thay vì /api/v1 */
  root?: boolean
  signal?: AbortSignal
}

const sessionExpiredError = () =>
  new ApiError(401, 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.', 'session_expired')

function buildUrl(path: string, { query, root }: Pick<RequestOptions, 'query' | 'root'>) {
  const url = new URL((root ? env.apiOrigin : env.apiBase) + path)
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, String(value))
  }
  return url.toString()
}

async function send(url: string, init: RequestInit): Promise<Response> {
  try {
    return await fetch(url, init)
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err
    // fetch chỉ ném lỗi khi không tới được server (mất mạng, sai địa chỉ, bị CORS chặn)
    throw new ApiError(0, 'Không kết nối được máy chủ. Kiểm tra mạng hoặc địa chỉ backend (VITE_API_URL).', 'network_error')
  }
}

async function parseBody(res: Response): Promise<unknown> {
  if (res.status === 204) return undefined
  const text = await res.text()
  if (!text) return undefined
  try {
    return JSON.parse(text)
  } catch {
    return text
  }
}

function jsonInit(method: string, body: unknown, token?: string, signal?: AbortSignal): RequestInit {
  const headers: Record<string, string> = { Accept: 'application/json' }
  // FormData: để trình duyệt tự đặt Content-Type kèm boundary
  const form = body instanceof FormData
  if (body !== undefined && !form) headers['Content-Type'] = 'application/json'
  if (token) headers.Authorization = `Bearer ${token}`
  return { method, headers, body: body === undefined ? undefined : form ? body : JSON.stringify(body), signal }
}

/** Multipart field "image" cho các endpoint ảnh: server tự tải lên Cloudflare R2 rồi lưu link */
export function imageForm(files: File[]) {
  const form = new FormData()
  for (const file of files) form.append('image', file)
  return form
}

// khớp Server/internal/upload: JPEG/PNG/WebP, tối đa 5MB mỗi ảnh
export const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp']
const MAX_IMAGE_BYTES = 5 << 20

/** Kiểm tra file trước khi gửi, trả thông báo lỗi hoặc null */
export function imageFilesError(files: File[], max: number) {
  if (files.length > max) return `Chọn tối đa ${max} ảnh mỗi lần.`
  if (files.some((f) => !IMAGE_TYPES.includes(f.type))) return 'Chỉ nhận ảnh JPEG, PNG hoặc WebP.'
  if (files.some((f) => f.size > MAX_IMAGE_BYTES)) return 'Mỗi ảnh tối đa 5MB.'
  return null
}

// POST /uploads: server tải lên R2, trả link để gửi vào image_urls khi tạo món / quán
export async function uploadImage(file: File) {
  const { url } = await apiRequest<{ url: string }>('/uploads', { method: 'POST', body: imageForm([file]) })
  return url
}

// ================= gia hạn phiên =================

let inflightRefresh: Promise<Session> | null = null

/** Thu hồi refresh token, lỗi thì bỏ qua (dùng khi đăng xuất / tài khoản mất quyền) */
export async function revokeRefreshToken(refreshToken: string) {
  try {
    await send(buildUrl('/auth/logout', {}), jsonInit('POST', { refresh_token: refreshToken }))
  } catch {
    // không chặn việc đăng xuất ở phía trình duyệt
  }
}

async function performRefresh(staleAccessToken: string): Promise<Session> {
  const current = readSession()
  if (!current) {
    endSession('expired')
    throw sessionExpiredError()
  }
  // Tab khác (hoặc request khác) đã gia hạn xong trong lúc chờ
  if (current.accessToken !== staleAccessToken && !isTokenExpired(current.accessToken)) return current

  const res = await send(buildUrl('/auth/refresh', {}), jsonInit('POST', { refresh_token: current.refreshToken }))
  const data = await parseBody(res)

  if (!res.ok) {
    if (res.status === 400 || res.status === 401) {
      // refresh token xoay vòng: nếu tab khác vừa đổi token thì dùng cặp mới thay vì đăng xuất
      const latest = readSession()
      if (latest && latest.refreshToken !== current.refreshToken) return latest
      endSession('expired')
      throw sessionExpiredError()
    }
    throw toApiError(res.status, data)
  }

  const next = sessionFromTokens(data as TokenResponse)
  // role được đọc lại từ DB mỗi lần refresh: tài khoản bị hạ quyền thì kết thúc phiên
  if (!isAdminToken(next.accessToken)) {
    void revokeRefreshToken(next.refreshToken)
    endSession('forbidden')
    throw new ApiError(403, 'Tài khoản không còn quyền quản trị.', 'not_admin')
  }
  writeSession(next)
  return next
}

/**
 * Gia hạn access token bằng refresh token. Chỉ chạy 1 lần dù nhiều request cùng gặp 401,
 * và dùng Web Locks để các tab không cùng lúc dùng 1 refresh token (backend chỉ cho dùng 1 lần).
 */
export function refreshSession(staleAccessToken: string): Promise<Session> {
  if (!inflightRefresh) {
    const run = () => performRefresh(staleAccessToken)
    const locked =
      typeof navigator !== 'undefined' && navigator.locks
        ? navigator.locks.request('pbl4-admin-refresh', run)
        : run()
    inflightRefresh = locked.finally(() => {
      inflightRefresh = null
    })
  }
  return inflightRefresh
}

async function getAccessToken(): Promise<string> {
  const s = readSession()
  if (!s) throw new ApiError(401, 'Bạn chưa đăng nhập.', 'no_session')
  // Gia hạn trước khi gửi để tránh 1 lượt 401 không cần thiết
  if (isTokenExpired(s.accessToken)) return (await refreshSession(s.accessToken)).accessToken
  return s.accessToken
}

// ================= gọi API =================

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, auth = true, signal } = options
  const url = buildUrl(path, options)

  let token = auth ? await getAccessToken() : undefined
  let res = await send(url, jsonInit(method, body, token, signal))

  if (res.status === 401 && token) {
    token = (await refreshSession(token)).accessToken
    res = await send(url, jsonInit(method, body, token, signal))
    if (res.status === 401) {
      endSession('expired')
      throw sessionExpiredError()
    }
  }

  const data = await parseBody(res)
  if (!res.ok) throw toApiError(res.status, data)
  return data as T
}
