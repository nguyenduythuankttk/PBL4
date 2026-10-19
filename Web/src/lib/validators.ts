// Quy tắc kiểm tra dùng chung, khớp với binding của backend (go-playground/validator).
// Email và URL dùng thẳng z.email() / z.httpUrl() của zod.

/** e164 của validator: dấu + và tối đa 15 chữ số */
export const E164_RE = /^\+[1-9]\d{1,14}$/
export const CLOCK_RE = /^([01]\d|2[0-3]):[0-5]\d$/

/** Số nguyên dương (ID trên đường dẫn) */
export function parsePositiveInt(value: string | undefined | null): number | null {
  if (!value || !/^\d+$/.test(value.trim())) return null
  const n = Number(value.trim())
  return Number.isSafeInteger(n) && n > 0 ? n : null
}

/** Giá: decimal(10,2) ở DB -> tối đa 8 chữ số phần nguyên, 2 chữ số thập phân, > 0 */
export function validatePrice(value: string): string | null {
  const v = value.trim().replace(',', '.')
  if (!v) return 'Nhập giá bán'
  if (!/^\d+(\.\d{1,2})?$/.test(v)) return 'Giá phải là số, tối đa 2 chữ số thập phân'
  const n = Number(v)
  if (n <= 0) return 'Giá phải lớn hơn 0'
  if (n >= 100_000_000) return 'Giá phải nhỏ hơn 100.000.000'
  return null
}

export function normalizePrice(value: string): string {
  return value.trim().replace(',', '.')
}
