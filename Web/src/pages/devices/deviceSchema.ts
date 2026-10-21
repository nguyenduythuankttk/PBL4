import { z } from 'zod'
import type { Device, DeviceInput } from '../../api/devices'

const coordinate = (label: string, limit: number) => z.string().trim()
  .min(1, `Nhập ${label.toLowerCase()}`)
  .refine((value) => /^-?\d+(\.\d+)?$/.test(value) && Math.abs(Number(value)) <= limit,
    `${label} phải là số từ -${limit} đến ${limit}`)

export const deviceSchema = z.object({
  name: z.string().trim().min(1, 'Nhập tên thiết bị').max(100, 'Tên thiết bị tối đa 100 ký tự'),
  latitude: coordinate('Vĩ độ', 90),
  longitude: coordinate('Kinh độ', 180),
})

export type DeviceFormValues = z.infer<typeof deviceSchema>

export function deviceToValues(device?: Device): DeviceFormValues {
  return {
    name: device?.name ?? '',
    latitude: device?.latitude == null ? '' : String(device.latitude),
    longitude: device?.longitude == null ? '' : String(device.longitude),
  }
}

export function toDeviceInput(values: DeviceFormValues): DeviceInput {
  return { name: values.name, latitude: Number(values.latitude), longitude: Number(values.longitude) }
}
