# PBL4 Admin Web

Trang quản trị (web admin) cho dự án PBL4, gọi trực tiếp API của backend Go trong thư mục `Server/`.

**Công nghệ:** Vite 8 · React 19 · TypeScript · React Router 8 · TanStack Query 5 · React Hook Form + Zod · Tailwind CSS 4 · lucide-react · sonner (thông báo).

## Chạy nhanh

Yêu cầu Node.js `^20.19` hoặc `>=22.12`, backend đang chạy (mặc định `http://localhost:8080`).

```bash
cd Web
npm install
cp .env.example .env      # sửa VITE_API_URL nếu backend chạy ở địa chỉ khác
npm run dev               # http://localhost:8000
```

Backend chỉ cho phép CORS từ `ADMIN_WEB_URL` (mặc định `http://localhost:8000`), nên dev server được cố định ở cổng 8000 (`strictPort`). Nếu đổi cổng hoặc deploy ở domain khác, thêm origin đó vào `ADMIN_WEB_URL` trong `Server/.env` (nhiều origin cách nhau bằng dấu phẩy).

### Biến môi trường

| Biến | Mặc định | Ý nghĩa |
| --- | --- | --- |
| `VITE_API_URL` | `http://localhost:8080` | Gốc của backend, **không** kèm `/api/v1` |

Biến `VITE_*` được nhúng lúc build: đổi giá trị thì phải chạy lại `npm run dev` / `npm run build`.

### Tài khoản admin

API đăng ký (`POST /auth/register`) luôn tạo tài khoản role `user`. Tài khoản admin được backend tạo lúc khởi động từ `ADMIN_EMAIL` / `ADMIN_PASSWORD` / `ADMIN_NAME` trong `Server/.env` (chỉ tạo khi email chưa có, không ghi đè mật khẩu). DB chỉ lưu bcrypt hash; mật khẩu nhập ở trang đăng nhập được gửi qua `POST /auth/login` và backend so với hash bằng bcrypt.

Admin chỉ đăng nhập bằng email + mật khẩu: web không có nút Google/Facebook, và backend từ chối đăng nhập Google/Facebook vào tài khoản role `admin`. Tài khoản không phải admin sẽ bị từ chối ở trang đăng nhập (refresh token vừa cấp cũng bị thu hồi).

## Lệnh

| Lệnh | Việc làm |
| --- | --- |
| `npm run dev` | Chạy dev server |
| `npm run build` | Kiểm tra kiểu (tsc) và build ra `dist/` |
| `npm run preview` | Xem bản build |
| `npm run typecheck` | Chỉ kiểm tra kiểu |
| `npm run lint` | oxlint |

`dist/` là web tĩnh: khi deploy cần cấu hình server trả `index.html` cho mọi đường dẫn (SPA fallback), vd `/foods/12`.

## Cấu trúc

```
src/
  api/          gọi API tập trung: client.ts (token, tự gia hạn, dịch lỗi), session.ts (lưu phiên),
                errors.ts (thông báo lỗi tiếng Việt), queryKeys.ts, và mỗi module 1 file
                (auth, users, foods, stores, menu, health)
  auth/         AuthProvider, RequireAdmin (chặn trang khi chưa đăng nhập admin), useMe
  components/
    layout/     khung trang: sidebar, topbar, menu người dùng, chuyển sáng/tối
    ui/         component dùng chung: Button, Field/Input/Select/Switch, Modal/ConfirmDialog,
                Pagination, TagInput, UrlListInput, Badge, Alert, EmptyState, ErrorState...
  pages/        mỗi trang 1 file, schema kiểm tra biểu mẫu đặt cạnh trang (*Schema.ts)
  lib/          tiện ích: định dạng, validator khớp backend, localStore, theme
  routes.tsx    khai báo route (mỗi trang tách chunk riêng)
```

## Xác thực và phân quyền

- Access token gửi qua header `Authorization: Bearer`, cặp token lưu ở `localStorage` (backend không dùng cookie) và đồng bộ giữa các tab.
- Access token sắp hết hạn hoặc API trả 401: tự gọi `POST /auth/refresh` (chỉ 1 lần dù nhiều request cùng lỗi, dùng Web Locks để các tab không dùng chung 1 refresh token) rồi gửi lại request.
- Refresh thất bại: xoá phiên, chuyển về `/login` với thông báo hết phiên; đăng nhập lại sẽ quay về đúng trang đang làm.
- Role đọc từ JWT. Sau khi gia hạn mà tài khoản không còn là admin: kết thúc phiên và báo không đủ quyền.
- Đăng xuất gọi `POST /auth/logout` để thu hồi refresh token.

## Trang và API

| Trang | API |
| --- | --- |
| Đăng nhập `/login` | `POST /auth/login`, `/auth/refresh`, `/auth/logout` |
| Tổng quan `/` | `GET /health`, `GET /users/me`, `GET /stores` (đếm quán) |
| Món ăn `/foods`, `/foods/new`, `/foods/:id` | `GET /foods/:id`, `POST/PATCH/DELETE /admin/foods…`, ảnh `POST/DELETE /admin/foods/:id/images…` |
| Quán ăn `/stores`, `/stores/new`, `/stores/:id` | `GET /stores?q=&page=&size=`, `GET /stores/:id`, `GET /stores/:id/images`, `POST/PATCH/DELETE /admin/stores…`, ảnh `POST/DELETE /admin/stores/:id/images…` |
| Menu quán `/stores/:id/menu` | `GET /stores/:id/menu…`, `POST/PATCH/DELETE /admin/stores/:id/menu…` |
| Hồ sơ `/profile` | `GET/PATCH /users/me` |

## Giới hạn do backend chưa có API

| Chức năng | Ảnh hưởng trên web |
| --- | --- |
| Danh sách / tìm kiếm món (`GET /foods`) | Trang Món ăn chỉ liệt kê món đã tạo hoặc mở trên trình duyệt này (dữ liệu vẫn tải từ `GET /foods/:id`); món khác tra cứu theo ID |
| `image_id` trong `GET /foods/:id` | Chỉ xoá được ảnh đã thêm từ trình duyệt này (lấy ID từ response của `POST /admin/foods/:id/images`) |
| Quản lý người dùng, phân quyền | Chỉ có trang Hồ sơ của tôi (`GET/PATCH /users/me`) |
| Đánh giá, lịch sử quét, thiết bị, huấn luyện mô hình | Chưa có trang |
