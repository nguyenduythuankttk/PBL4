import { apiRequest } from './client'
import type { PageQuery, Paginated } from './types'

export interface Device {
  device_id: number
  name: string
  owner_id: string
  role: 'owner' | 'member' | 'admin'
  latitude: number | null
  longitude: number | null
  last_seen_at: string | null
  created_at: string
}

export interface DeviceInput {
  name: string
  latitude: number
  longitude: number
}

export interface CreatedDevice extends Device {
  device_key: string
}

/** QR chia sẻ: app mobile quét qr_content để tham gia thiết bị, mã hết hạn sau 10 phút */
export interface DeviceShare {
  code: string
  qr_content: string
  expires_at: string
}

export interface DeviceListQuery extends PageQuery {
  q?: string
}

export function listDevices(query: DeviceListQuery, signal?: AbortSignal) {
  return apiRequest<Paginated<Device>>('/admin/devices', { query: { ...query }, signal })
}

export function createDevice(input: DeviceInput) {
  return apiRequest<CreatedDevice>('/admin/devices', { method: 'POST', body: input })
}

export function updateDevice(id: number, input: DeviceInput) {
  return apiRequest<Device>(`/admin/devices/${id}`, { method: 'PATCH', body: input })
}

/** Chỉ chủ thiết bị gọi được; tạo mã mới thì mã cũ hết hiệu lực */
export function shareDevice(id: number) {
  return apiRequest<DeviceShare>(`/devices/${id}/share`, { method: 'POST' })
}
