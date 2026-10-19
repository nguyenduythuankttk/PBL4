import { apiRequest } from './client'
import type { HealthResponse } from './types'

// GET /health (nằm ngoài /api/v1)
export async function checkHealth(signal?: AbortSignal) {
  const started = performance.now()
  const res = await apiRequest<HealthResponse>('/health', { auth: false, root: true, signal })
  return { ...res, latencyMs: Math.round(performance.now() - started) }
}
