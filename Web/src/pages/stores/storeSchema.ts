import { z } from 'zod'
import type { CreateStoreInput, Store, UpdateStoreInput } from '../../api/types'
import { CLOCK_RE } from '../../lib/validators'

const DECIMAL_RE = /^-?\d+(\.\d+)?$/
const PHONE_RE = /^\+?[\d\s.-]+$/

const coordinate = (label: string, limit: number) =>
  z
    .string()
    .trim()
    .min(1, `Nhập ${label.toLowerCase()}`)
    .refine((v) => DECIMAL_RE.test(v) && Math.abs(Number(v)) <= limit, `${label} phải là số từ -${limit} đến ${limit}`)

// Khớp binding của CreateRequest trong Server/internal/store/dto.go
export const storeSchema = z
  .object({
    name: z.string().trim().min(1, 'Nhập tên quán').max(255, 'Tên quán tối đa 255 ký tự'),
    address: z.string().trim().min(1, 'Nhập địa chỉ').max(255, 'Địa chỉ tối đa 255 ký tự'),
    phone: z
      .string()
      .trim()
      .max(20, 'Số điện thoại tối đa 20 ký tự')
      .refine((v) => !v || PHONE_RE.test(v), 'Số điện thoại chỉ gồm chữ số, dấu +, khoảng trắng, dấu chấm, gạch ngang'),
    place_id: z.string().trim().max(255, 'Place ID tối đa 255 ký tự'),
    latitude: coordinate('Vĩ độ', 90),
    longitude: coordinate('Kinh độ', 180),
    open_time: z.string().regex(CLOCK_RE, 'Chọn giờ mở cửa'),
    close_time: z.string().regex(CLOCK_RE, 'Chọn giờ đóng cửa'),
    image_urls: z.array(z.httpUrl('URL ảnh không hợp lệ')).max(10, 'Tối đa 10 ảnh'),
  })
  // backend coi open == close là luôn đóng cửa
  .refine((v) => v.open_time !== v.close_time, {
    path: ['close_time'],
    message: 'Giờ đóng cửa phải khác giờ mở cửa',
  })

export type StoreFormValues = z.infer<typeof storeSchema>

export const emptyStoreValues: StoreFormValues = {
  name: '',
  address: '',
  phone: '',
  place_id: '',
  latitude: '',
  longitude: '',
  open_time: '07:00',
  close_time: '22:00',
  image_urls: [],
}

export function toCreateStoreInput(v: StoreFormValues): CreateStoreInput {
  return {
    name: v.name,
    address: v.address,
    latitude: Number(v.latitude),
    longitude: Number(v.longitude),
    open_time: v.open_time,
    close_time: v.close_time,
    // place_id là cột unique: không gửi chuỗi rỗng, nếu không quán thứ 2 để trống sẽ bị báo trùng
    ...(v.place_id ? { place_id: v.place_id } : {}),
    ...(v.phone ? { phone: v.phone } : {}),
    ...(v.image_urls.length ? { image_urls: v.image_urls } : {}),
  }
}

export function storeToValues(store: Store): StoreFormValues {
  return {
    name: store.name,
    address: store.address,
    phone: store.phone ?? '',
    place_id: store.place_id ?? '',
    latitude: String(store.latitude),
    longitude: String(store.longitude),
    open_time: store.open_time,
    close_time: store.close_time,
    image_urls: [],
  }
}

/** PATCH chỉ gửi trường đã đổi; phone / place_id để trống thì gửi "" để backend xoá giá trị cũ */
export function toUpdateStoreInput(v: StoreFormValues, original: Store): UpdateStoreInput {
  const patch: UpdateStoreInput = {}
  if (v.name !== original.name) patch.name = v.name
  if (v.address !== original.address) patch.address = v.address
  if (v.phone !== (original.phone ?? '')) patch.phone = v.phone
  if (v.place_id !== (original.place_id ?? '')) patch.place_id = v.place_id
  if (Number(v.latitude) !== original.latitude) patch.latitude = Number(v.latitude)
  if (Number(v.longitude) !== original.longitude) patch.longitude = Number(v.longitude)
  if (v.open_time !== original.open_time) patch.open_time = v.open_time
  if (v.close_time !== original.close_time) patch.close_time = v.close_time
  return patch
}
