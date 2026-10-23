import type { FoodListQuery, MenuSize, PageQuery, StoreListQuery, TargetKind } from './types'
import type { DeviceListQuery } from './devices'

// Khoá cache của TanStack Query, gom một chỗ để invalidate cho đúng
export const queryKeys = {
  me: ['me'] as const,
  health: ['health'] as const,
  allDevices: ['devices'] as const,
  devices: (query: DeviceListQuery) => ['devices', 'list', query] as const,
  scans: (query: PageQuery) => ['scans', 'list', query] as const,
  /** trạng thái nhận diện trực tiếp từ AI service */
  live: ['live'] as const,
  sizes: ['sizes'] as const,
  foodLists: ['foods', 'list'] as const,
  foods: (query: FoodListQuery) => ['foods', 'list', query] as const,
  food: (id: number) => ['food', id] as const,
  foodImages: (id: number) => ['food', id, 'images'] as const,
  allStores: ['stores'] as const,
  storeLists: ['stores', 'list'] as const,
  stores: (query: StoreListQuery) => ['stores', 'list', query] as const,
  store: (id: number) => ['stores', 'detail', id] as const,
  storeImages: (id: number) => ['stores', 'detail', id, 'images'] as const,
  storeSuggestions: ['stores', 'suggestions'] as const,
  /** mọi menu của mọi quán (menu JOIN tên món nên phải làm mới khi sửa / xoá món) */
  allMenus: ['menu'] as const,
  menu: (storeId: number) => ['menu', storeId] as const,
  menuItem: (storeId: number, foodId: number, size: MenuSize) => ['menu', storeId, 'item', foodId, size] as const,
  profile: (id: string) => ['profile', id] as const,
  reviews: (kind: TargetKind, id: number) => ['reviews', kind, id] as const,
  reviewList: (kind: TargetKind, id: number, query: PageQuery) => ['reviews', kind, id, 'list', query] as const,
  review: (kind: TargetKind, id: number, reviewId: number) => ['reviews', kind, id, 'detail', reviewId] as const,
  favorites: ['favorites'] as const,
  favoriteList: (kind: TargetKind, query: PageQuery) => ['favorites', kind, 'list', query] as const,
  favorite: (kind: TargetKind, id: number) => ['favorites', kind, 'detail', id] as const,
  history: ['search-history'] as const,
  historyList: (query: FoodListQuery) => ['search-history', 'list', query] as const,
  historyItem: (id: number) => ['search-history', 'detail', id] as const,
}
