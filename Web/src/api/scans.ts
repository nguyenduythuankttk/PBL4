import { env } from '../config/env'
import { apiRequest } from './client'
import { ApiError } from './errors'
import type { PageQuery, Paginated } from './types'

// ================= kết quả đã lưu (backend Go) =================

/** Khớp ResultItem trong Server/internal/scan/dto.go */
export interface ScanResult {
  rank: number
  food_id: number
  food_name: string
  confidence: number
}

/** Khớp Response trong Server/internal/scan/dto.go */
export interface Scan {
  scan_id: number
  user_id: string
  device_id: number | null
  image_url: string
  source: 'ESP32' | 'Upload'
  latitude: number | null
  longitude: number | null
  confirmed_food_id: number | null
  confirmed_at: string | null
  created_at: string
  results: ScanResult[]
}

/** Scan của chính admin + thiết bị admin là chủ / được chia sẻ, mới nhất trước */
export function listScans(query: PageQuery, signal?: AbortSignal) {
  return apiRequest<Paginated<Scan>>('/scans', { query: { ...query }, signal })
}

// ================= nhận diện trực tiếp (AI service, demo_web.py) =================

export interface LiveDish {
  code: string
  name: string
  confidence: number
}

/** Trạng thái demo_web.py trả ở /api/result */
export interface LiveResult {
  /** waiting: chưa có hình · lost: mất tín hiệu · none: dưới ngưỡng · confirming: đang đếm · confirmed: đã chốt */
  status: 'waiting' | 'lost' | 'none' | 'confirming' | 'confirmed'
  current: LiveDish | null
  confirmed: (LiveDish & { time: string }) | null
  streak: number
  top3: LiveDish[]
  threshold: number
  confirm_frames: number
  infer_ms: number | null
  /** AI service có device key: món đã chốt được gửi sang Go để lưu */
  report_to_go?: boolean
}

export const liveVideoUrl = `${env.aiOrigin}/video`

export async function getLiveResult(signal?: AbortSignal): Promise<LiveResult> {
  let res: Response
  try {
    res = await fetch(`${env.aiOrigin}/api/result`, { cache: 'no-store', signal })
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') throw err
    throw new ApiError(0, `Không kết nối được AI service tại ${env.aiOrigin}. Chạy python demo_web.py (VITE_AI_URL).`, 'network_error')
  }
  if (!res.ok) throw new ApiError(res.status, `AI service trả lỗi ${res.status}`)
  return res.json() as Promise<LiveResult>
}
