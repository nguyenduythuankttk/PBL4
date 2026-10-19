const vnd = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 2 })
const number = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 6 })
const time = new Intl.DateTimeFormat('vi-VN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
const dateTime = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short' })

/** Giá từ backend là chuỗi decimal, vd "45000" */
export function formatPrice(price: string | number): string {
  const n = typeof price === 'number' ? price : Number(price)
  return Number.isFinite(n) ? vnd.format(n) : String(price)
}

export function formatNumber(n: number): string {
  return number.format(n)
}

export function formatTime(d: Date | number): string {
  return time.format(d)
}

export function formatDateTime(d: Date | number | string): string {
  const date = d instanceof Date ? d : new Date(d)
  return Number.isNaN(date.getTime()) ? '' : dateTime.format(date)
}

/** "HH:MM" -> số phút trong ngày */
export function clockToMinutes(v: string): number {
  const [h, m] = v.split(':').map(Number)
  return h * 60 + m
}

/** Quán mở qua đêm khi giờ đóng cửa sớm hơn giờ mở cửa (logic giống backend) */
export function isOvernight(open: string, close: string): boolean {
  return clockToMinutes(close) < clockToMinutes(open)
}

export function initials(name: string | undefined | null): string {
  const parts = (name ?? '').trim().split(/\s+/).filter(Boolean)
  if (!parts.length) return '?'
  const first = parts[0][0] ?? ''
  const last = parts.length > 1 ? (parts[parts.length - 1][0] ?? '') : ''
  return (first + last).toUpperCase()
}

export function mapsUrl(lat: number, lng: number): string {
  return `https://www.google.com/maps/search/?api=1&query=${lat},${lng}`
}
