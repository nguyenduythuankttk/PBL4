import { createLocalStore } from './localStore'

/*
 * Ghi nhớ ID món đã mở cho các tiện ích trong trình duyệt.
 * Danh sách món chính và gợi ý menu được tải trực tiếp từ GET /foods.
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
