import { createLocalStore } from './localStore'

/*
 * Backend chưa có API danh sách món (GET /foods). Để trang quản trị vẫn dùng được,
 * trình duyệt ghi nhớ ID các món admin đã tạo hoặc mở; dữ liệu món luôn tải lại từ GET /foods/:id.
 */

const MAX_RECENT_FOODS = 30

const isIdArray = (v: unknown): number[] | null =>
  Array.isArray(v) ? v.filter((x): x is number => Number.isSafeInteger(x) && x > 0) : null

// ---------- món đã tạo / mở gần đây ----------

export const recentFoodIds = createLocalStore<number[]>('pbl4.admin.recentFoods', [], isIdArray)

export function rememberFood(id: number) {
  recentFoodIds.set((ids) => [id, ...ids.filter((x) => x !== id)].slice(0, MAX_RECENT_FOODS))
}

export function forgetFood(id: number) {
  recentFoodIds.set((ids) => (ids.includes(id) ? ids.filter((x) => x !== id) : ids))
}
