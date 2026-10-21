/** Lỗi trả về từ API, message đã dịch sang tiếng Việt để hiển thị thẳng cho người dùng */
export class ApiError extends Error {
  readonly status: number
  /** Nguyên văn lỗi backend gửi về (field "error"), hoặc mã nội bộ của frontend */
  readonly code: string

  constructor(status: number, message: string, code = '') {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

// Lỗi backend trả về dạng {"error": "<chuỗi tiếng Anh>"}; khoá viết thường
const KNOWN_ERRORS: Record<string, string> = {
  'invalid email or password': 'Email hoặc mật khẩu không đúng.',
  'invalid or expired refresh token': 'Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại.',
  'invalid or expired token': 'Phiên đăng nhập không hợp lệ hoặc đã hết hạn.',
  'missing authorization header': 'Bạn chưa đăng nhập.',
  'invalid token subject': 'Phiên đăng nhập không hợp lệ.',
  unauthorized: 'Bạn chưa đăng nhập.',
  forbidden: 'Bạn không có quyền thực hiện thao tác này.',
  'email already in use': 'Email đã được sử dụng.',
  'phone already in use': 'Số điện thoại đã được sử dụng.',
  'email or phone already in use': 'Email hoặc số điện thoại đã được sử dụng.',
  'duplicated key not allowed': 'Dữ liệu bị trùng (email hoặc số điện thoại đã được sử dụng).',
  'password must be at most 72 bytes': 'Mật khẩu quá dài (tối đa 72 byte).',
  'user not found': 'Không tìm thấy tài khoản.',
  'food not found': 'Không tìm thấy món ăn.',
  'provide either food_name or food_id': 'Vui lòng nhập tên món ăn.',
  'multiple foods have this name': 'Có nhiều món cùng tên. Hãy đổi tên để phân biệt trong danh mục Món ăn rồi thử lại.',
  'food is not sold in this size': 'Món ăn không có kích cỡ này. Hãy chọn kích cỡ khác.',
  'image not found': 'Không tìm thấy ảnh.',
  'label already exists': 'Label đã tồn tại, hãy chọn label khác.',
  'store not found': 'Không tìm thấy quán.',
  'device not found': 'Không tìm thấy thiết bị ESP.',
  'only the device owner can do this': 'Chỉ tài khoản đã đăng ký thiết bị mới làm được thao tác này.',
  'device name must contain 1 to 100 characters': 'Tên thiết bị phải có từ 1 đến 100 ký tự.',
  'provide both latitude (-90 to 90) and longitude (-180 to 180)': 'Nhập đủ vĩ độ từ -90 đến 90 và kinh độ từ -180 đến 180.',
  'place_id already exists': 'Place ID đã được dùng cho một quán khác.',
  'menu item already exists': 'Món này (cùng size) đã có trong menu của quán.',
  'menu item not found': 'Không tìm thấy món trong menu.',
  'store or food not found': 'Không tìm thấy quán hoặc món ăn (có thể vừa bị xoá).',
  'price must be greater than 0': 'Giá phải lớn hơn 0.',
  'size must be s, m or l': 'Size phải là S, M hoặc L.',
  'unknown size': 'Kích cỡ không tồn tại. Vui lòng tải lại danh sách kích cỡ.',
  'cannot delete the last image of a food': 'Món ăn phải có ít nhất một ảnh.',
  'review not found': 'Không tìm thấy đánh giá hoặc bạn không có quyền sửa đánh giá này.',
  'favorite not found': 'Món hoặc quán chưa có trong danh sách yêu thích.',
  'history not found': 'Không tìm thấy mục lịch sử này.',
  'provide score, comment or image_urls': 'Nhập điểm, nội dung hoặc ảnh cần thay đổi.',
  'images must be uploaded via /uploads': 'Ảnh phải được tải lên từ máy, không dùng link ngoài.',
  'suggestion not found': 'Đề nghị này đã được duyệt hoặc từ chối.',
  'internal server error': 'Máy chủ gặp lỗi, vui lòng thử lại sau.',
  'only jpeg, png, webp are allowed': 'Chỉ nhận ảnh JPEG, PNG hoặc WebP.',
  'cannot read image': 'Không đọc được ảnh hoặc ảnh lớn hơn 5MB.',
  'upload failed': 'Tải ảnh lên thất bại, vui lòng thử lại.',
  'image upload is not configured': 'Máy chủ chưa cấu hình nơi lưu ảnh (Cloudflare R2).',
}

// Tên field trong struct Go -> nhãn hiển thị
const FIELD_LABELS: Record<string, string> = {
  Name: 'Tên',
  Label: 'Label',
  SearchKey: 'Từ khoá tìm kiếm',
  Description: 'Mô tả',
  ImageURLs: 'Ảnh',
  Images: 'Ảnh',
  URL: 'URL ảnh',
  URLs: 'Danh sách ảnh',
  PlaceID: 'Place ID',
  Address: 'Địa chỉ',
  Phone: 'Số điện thoại',
  Latitude: 'Vĩ độ',
  Longitude: 'Kinh độ',
  OpenTime: 'Giờ mở cửa',
  CloseTime: 'Giờ đóng cửa',
  Email: 'Email',
  Password: 'Mật khẩu',
  Username: 'Tên người dùng',
  AvatarURL: 'Ảnh đại diện',
  FoodID: 'Mã món',
  FoodName: 'Tên món',
  Size: 'Size',
  Sizes: 'Kích cỡ',
  Score: 'Điểm đánh giá',
  Comment: 'Nội dung đánh giá',
  Keyword: 'Từ khoá',
  Price: 'Giá',
  RefreshToken: 'Refresh token',
}

const TAG_MESSAGES: Record<string, string> = {
  required: 'là bắt buộc',
  email: 'không phải email hợp lệ',
  url: 'không phải URL hợp lệ',
  max: 'vượt quá độ dài cho phép',
  min: 'quá ngắn',
  latitude: 'phải nằm trong khoảng -90 đến 90',
  longitude: 'phải nằm trong khoảng -180 đến 180',
  e164: 'phải theo định dạng quốc tế, ví dụ +84901234567',
  oneof: 'không nằm trong các giá trị cho phép',
}

const VALIDATION_RE = /Key: '[^']*?\.?([A-Za-z]+)(?:\[\d+\])?' Error:Field validation for '[^']+' failed on the '([^']+)' tag/g

function translateValidation(raw: string): string | null {
  const parts: string[] = []
  for (const m of raw.matchAll(VALIDATION_RE)) {
    const field = FIELD_LABELS[m[1]] ?? m[1]
    const reason = TAG_MESSAGES[m[2]] ?? `không hợp lệ (${m[2]})`
    const text = `${field} ${reason}`
    if (!parts.includes(text)) parts.push(text)
  }
  return parts.length ? `Dữ liệu không hợp lệ: ${parts.join('; ')}.` : null
}

function defaultMessage(status: number): string {
  if (status === 0) return 'Không kết nối được máy chủ. Kiểm tra mạng hoặc địa chỉ backend.'
  if (status === 400) return 'Dữ liệu gửi lên không hợp lệ.'
  if (status === 401) return 'Phiên đăng nhập không hợp lệ hoặc đã hết hạn.'
  if (status === 403) return 'Bạn không có quyền thực hiện thao tác này.'
  if (status === 404) return 'Không tìm thấy dữ liệu hoặc chức năng chưa được backend hỗ trợ.'
  if (status === 409) return 'Dữ liệu bị trùng với bản ghi đã có.'
  if (status >= 500) return 'Máy chủ gặp lỗi, vui lòng thử lại sau.'
  return `Yêu cầu thất bại (mã ${status}).`
}

export function translateError(status: number, raw: string): string {
  const text = raw.trim()
  const known = KNOWN_ERRORS[text.toLowerCase()]
  if (known) return known

  const validation = translateValidation(text)
  if (validation) return validation

  if (/gio khong hop le/i.test(text)) return 'Giờ không hợp lệ, dùng định dạng HH:MM (00:00 – 23:59).'
  if (status === 400 && /^invalid [a-z_]+$/i.test(text)) return 'ID trên đường dẫn không hợp lệ.'
  if (status === 400 && /json|unmarshal|cannot|decimal|EOF/i.test(text)) return 'Dữ liệu gửi lên sai định dạng.'
  if (/duplicate/i.test(text)) return 'Dữ liệu bị trùng với bản ghi đã có.'

  return defaultMessage(status)
}

export function toApiError(status: number, body: unknown): ApiError {
  let raw = ''
  if (body && typeof body === 'object' && 'error' in body && typeof body.error === 'string') raw = body.error
  else if (typeof body === 'string') raw = body
  return new ApiError(status, translateError(status, raw), raw)
}

/** Lấy thông điệp hiển thị được từ một lỗi bất kỳ */
export function errorMessage(err: unknown, fallback = 'Đã có lỗi xảy ra, vui lòng thử lại.'): string {
  if (err instanceof ApiError) return err.message
  if (err instanceof Error && err.message) return err.message
  return fallback
}

export function isApiError(err: unknown, status?: number): err is ApiError {
  return err instanceof ApiError && (status === undefined || err.status === status)
}
