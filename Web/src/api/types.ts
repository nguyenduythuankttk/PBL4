// Kiểu dữ liệu khớp với DTO của backend Go (Server/internal/*/dto.go)

export interface TokenResponse {
  access_token: string
  refresh_token: string
  token_type: string
  /** số giây access token còn hạn */
  expires_in: number
}

// ---------- users ----------

export interface Profile {
  username: string
  email: string
  phone: string | null
  avatar_url: string | null
  role: string
}

export interface PublicProfile {
  username: string
  avatar_url: string | null
}

export interface UpdateProfileInput {
  username?: string
  email?: string
  phone?: string
}

// ---------- foods ----------

export interface Food {
  food_id: number
  name: string
  label: string
  search_key: string[] | null
  description: string | null
  /** URL ảnh, ảnh bìa đứng đầu */
  images: string[] | null
  sizes: string[]
}

export interface FoodSize {
  code: string
  name: string
  sort_order: number
}

export interface PageQuery {
  page?: number
  size?: number
}

export interface FoodListQuery extends PageQuery {
  q?: string
}

/** Ảnh của món / quán (ImageResponse ở backend) */
export interface ImageItem {
  image_id: number
  url: string
  is_cover: boolean
  sort_order: number
}

export interface CreateFoodInput {
  name: string
  label: string
  search_key: string[]
  description?: string
  image_urls: string[]
  sizes: string[]
}

export interface UpdateFoodInput {
  name?: string
  label?: string
  search_key?: string[]
  description?: string
}

// ---------- stores ----------

export interface Store {
  store_id: number
  place_id: string | null
  name: string
  address: string
  phone: string | null
  images: string[] | null
  latitude: number
  longitude: number
  /** "HH:MM" */
  open_time: string
  close_time: string
  /** đang trong giờ mở cửa (backend tính theo giờ server) */
  is_open: boolean
  rating: number
  rating_count: number
}

export interface StoreListQuery {
  q?: string
  page?: number
  /** tối đa 30 */
  size?: number
}

export interface Paginated<T> {
  items: T[]
  total: number
  page: number
  size: number
}

export interface CreateStoreInput {
  place_id?: string
  name: string
  address: string
  phone?: string
  image_urls?: string[]
  latitude: number
  longitude: number
  open_time: string
  close_time: string
}

/** Trường không gửi thì giữ nguyên; place_id / phone gửi "" để xoá */
export interface UpdateStoreInput {
  place_id?: string
  name?: string
  address?: string
  phone?: string
  latitude?: number
  longitude?: number
  open_time?: string
  close_time?: string
}

// ---------- menu ----------

export type MenuSize = string

export interface MenuItem {
  food_id: number
  food_name: string
  size: MenuSize
  /** decimal dạng chuỗi, vd "45000" */
  price: string
  is_available: boolean
}

export interface CreateMenuItemInput {
  food_name: string
  size: MenuSize
  /** gửi dạng chuỗi để backend đọc decimal không bị sai số */
  price: string
  is_available: boolean
}

export interface UpdateMenuItemInput {
  price?: string
  is_available?: boolean
}

export interface HealthResponse {
  status: string
}

export type TargetKind = 'foods' | 'stores'

export interface Review {
  review_id: number
  food_id?: number
  store_id?: number
  user_id: string
  score: number
  comment: string | null
  /** link ảnh trên R2 */
  images: string[]
  created_at: string
  updated_at: string
}

export interface CreateReviewInput {
  score: number
  comment?: string
  /** tối đa 5 link lấy từ POST /uploads */
  image_urls?: string[]
}

/** Đề nghị quán do người dùng gửi, chờ admin duyệt (Server/internal/store/suggestion.go) */
export interface StoreSuggestion {
  suggestion_id: number
  user_id: string
  name: string
  address: string
  phone: string | null
  latitude: number
  longitude: number
  open_time: string
  close_time: string
  images: string[]
  created_at: string
}

export interface Favorite {
  food_id?: number
  store_id?: number
  created_at: string
}

export interface SearchHistory {
  history_id: number
  keyword: string
  created_at: string
}
