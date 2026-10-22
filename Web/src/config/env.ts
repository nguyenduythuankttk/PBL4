const DEFAULT_API_URL = 'http://localhost:8080'
const DEFAULT_AI_URL = 'http://localhost:8002'

const apiOrigin = (import.meta.env.VITE_API_URL ?? '').trim().replace(/\/+$/, '') || DEFAULT_API_URL
const aiOrigin = (import.meta.env.VITE_AI_URL ?? '').trim().replace(/\/+$/, '') || DEFAULT_AI_URL

if (import.meta.env.DEV && !import.meta.env.VITE_API_URL) {
  console.warn(`[env] Chưa đặt VITE_API_URL, dùng mặc định ${DEFAULT_API_URL}`)
}

export const env = {
  /** Gốc server, dùng cho /health */
  apiOrigin,
  /** Tiền tố của mọi API nghiệp vụ */
  apiBase: `${apiOrigin}/api/v1`,
  /** AI service đang đọc camera (AI/ai-service/demo_web.py): /video và /api/result */
  aiOrigin,
} as const
