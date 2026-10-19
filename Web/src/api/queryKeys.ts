import type { MenuSize, StoreListQuery } from './types'

// Khoá cache của TanStack Query, gom một chỗ để invalidate cho đúng
export const queryKeys = {
  me: ['me'] as const,
  health: ['health'] as const,
  food: (id: number) => ['food', id] as const,
  foodImages: (id: number) => ['food', id, 'images'] as const,
  allStores: ['stores'] as const,
  storeLists: ['stores', 'list'] as const,
  stores: (query: StoreListQuery) => ['stores', 'list', query] as const,
  store: (id: number) => ['stores', 'detail', id] as const,
  storeImages: (id: number) => ['stores', 'detail', id, 'images'] as const,
  /** mọi menu của mọi quán (menu JOIN tên món nên phải làm mới khi sửa / xoá món) */
  allMenus: ['menu'] as const,
  menu: (storeId: number) => ['menu', storeId] as const,
  menuItem: (storeId: number, foodId: number, size: MenuSize) => ['menu', storeId, 'item', foodId, size] as const,
}
