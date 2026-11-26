# PBL4 — Hệ thống hỗ trợ khám phá ẩm thực địa phương

ESP32-CAM quay liên tục → AI nhận diện món ăn Việt (30 món, ResNet-50 fine-tune) → backend Go lưu kết quả → web quản trị và app Android hiển thị.

## Kiến trúc

```
ESP32-CAM ──:81/stream──► AI demo_web.py (:8002) ── chốt món (≥ 0,6 trong 5 khung) ──► POST /devices/recognitions
   │                         │ /video, /api/result                                        │
   │                         ▼                                                            ▼
   │                    Web admin /live                                        Backend Go (:8080) ── MySQL (người dùng, món, quán, scan, thiết bị)
   │                                                                               │      └─ MongoDB (đánh giá, bài đăng)
   └─ nút chụp / GET /scan ── 1 ảnh ──► POST /devices/scans ──► Go gọi AI server.py (:8001)   └─ R2 hoặc UPLOAD_DIR (ảnh)
                                                                                   ▼
                                                                   App Android (GET /scans), Web admin (:8000)
```

| Thư mục | Nội dung | Công nghệ |
|---|---|---|
| `AI/ai-service/` | Nhận diện món: đọc stream, chạy model ONNX, logic chốt nhiều khung, gửi kết quả sang Go | Python, onnxruntime, OpenCV |
| `Server/` | API chính `/api/v1`: tài khoản (JWT, OTP email, Google/Facebook), món, quán, menu, thiết bị, scan, đánh giá, bài đăng | Go, Gin, GORM, MySQL, MongoDB |
| `Web/` | Trang quản trị (món, quán, thiết bị, camera nhận diện) | HTML/JS, Vite, Tailwind |
| `Mobile/` | App cho du khách | Android, Kotlin, Jetpack Compose |
| `Firmware/esp32-cam/` | Firmware ESP32-CAM: phát stream, báo IP lên server, nút chụp dự phòng | Arduino (ESP32) |
| `scripts/` | Script khởi động demo trên Windows | PowerShell |

Hai luồng nhận diện:
- **Luồng chính (stream):** AI xem video liên tục, chỉ công nhận món khi cùng 1 món đạt ngưỡng 0,6 trong 5 lần đoán liên tiếp, rồi gửi đúng kết quả đó sang Go (Go không đoán lại).
- **Luồng dự phòng (chụp 1 ảnh):** nút GPIO13 hoặc `GET http://<IP ESP32>/scan`, và ảnh tải lên từ app. Go gửi ảnh sang `server.py` để đoán.

Cả hai luồng đều qua ngưỡng `AI_MIN_CONFIDENCE`: dưới ngưỡng thì scan trả `"recognized": false` (không nhận diện được / không phải món ăn).

## Cần cài

| Công cụ | Phiên bản | Dùng cho |
|---|---|---|
| Go | theo `Server/go.mod` (1.26.5) | Server; test cần CGO (gcc) vì dùng SQLite |
| Python | 3.10 trở lên | AI service (`pip install -r AI/ai-service/requirements.txt`) |
| Node.js | 20.19+ hoặc 22.12+ | Web admin |
| MySQL 8 + MongoDB | — | Database của Server |
| Arduino IDE + gói **esp32 by Espressif** | — | Nạp firmware |
| Android Studio | — | App |

## Chuẩn bị model AI

Các file này không có trên GitHub (repo chưa có bản Release): xin người phụ trách AI rồi đặt vào các đường dẫn tính từ gốc repo. `backbone.onnx` + `head.npz` tự tách được từ `food30.onnx` bằng `AI/tools/tach_model.py`; `base_features.npz` tính 1 lần trên Kaggle bằng `AI/tools/build_base_features.py`.

| File | Đường dẫn | Dùng cho |
|---|---|---|
| `food30.onnx` | `AI/ai-service/model/food30.onnx` | Nhận diện 30 món bằng model gốc |
| `backbone.onnx` | `AI/ai-service/model/backbone.onnx` | Trích đặc trưng ảnh để train thêm món |
| `head.npz` | `AI/ai-service/model/head.npz` | Lớp phân loại ban đầu |
| `base_features.npz` | `AI/ai-service/data/base/base_features.npz` | Đặc trưng của 30 món gốc để train và kiểm định |

Hướng dẫn chạy AI và quản lý các phiên bản model nằm trong [AI/ai-service/README.txt](AI/ai-service/README.txt).

## Cấu hình (không commit file nào dưới đây)

| File | Tạo từ | Điền gì |
|---|---|---|
| `Server/.env` | `Server/.env.example` | MySQL, MongoDB, `JWT_SECERT`, tài khoản admin, R2 hoặc `UPLOAD_DIR`, `AI_MIN_CONFIDENCE` |
| `Web/.env` | `Web/.env.example` | `VITE_API_URL`, `VITE_AI_URL` |
| `Firmware/esp32-cam/secrets.h` | `Firmware/esp32-cam/secrets.example.h` | WiFi, `SERVER_URL` (IP LAN của laptop), `DEVICE_KEY` |
| `Mobile/local.properties` | — | `API_URL=http://<IP LAN laptop>:8080`, key Vietmap |
| `.env` (thư mục gốc) | `.env.example` | Chạy bằng Docker: mật khẩu database, địa chỉ public, key của server |

**Device key bị lộ** (lỡ commit, gửi nhầm): web admin → Thiết bị → **Tạo lại key** (`POST /api/v1/devices/:id/rotate-key`). Key cũ hết hiệu lực ngay; dán key mới vào `secrets.h` rồi nạp lại firmware.

## Chạy bằng Docker (deploy)

MySQL, MongoDB, server Go, AI và web admin chạy chung bằng `docker-compose.yml`, mọi cấu hình nằm trong `.env` ở thư mục gốc.

1. `cp .env.example .env` rồi điền (khi deploy đổi các địa chỉ `localhost` thành IP / tên miền của máy chủ).
2. Đặt model vào `AI/ai-service/model/food30.onnx`. Muốn mang dữ liệu cũ sang: chép `db/mysql/pbl4.sql.gz` và `db/mongo/pbl4.archive.gz` (không có trên GitHub) vào máy chủ; volume còn trống thì container tự nạp.
3. `docker compose up -d --build` → API `http://<máy chủ>:8080/health`, web admin `http://<máy chủ>:8000`. Không có dump thì database trống: server tự tạo bảng và tài khoản admin, nhập món như bước 4 phần Chạy demo.

Sau mỗi lần `git pull`: chạy lại `docker compose up -d --build`. Dữ liệu nằm trong volume nên không mất. Muốn nạp lại từ file dump mới: `docker compose down -v` (xoá hết dữ liệu trong Docker) rồi `up` lại.

MySQL, MongoDB, AI chỉ mở cho chính máy đó (127.0.0.1): MySQL `3308`, MongoDB `27018`, AI `8001` (đổi bằng `MYSQL_PORT`, `MONGO_PORT`, `AI_PORT` trong `.env`). Chạy server ngoài Docker (`go run`) dùng database này thì sửa `Server/.env`: `DB_HOST=127.0.0.1`, `DB_PORT=3308`, `DB_USER`/`DB_PASSWORD` giống `.env` gốc, `MONGO_URI=mongodb://<MONGO_USER>:<MONGO_PASSWORD>@127.0.0.1:27018/?authSource=admin`, và đặt `PORT` khác 8080 (server trong Docker đang giữ 8080) hoặc `docker compose stop api` trước.

## Chạy demo

1. Bật MySQL và MongoDB.
2. Kiểm tra mọi thứ (không bật gì): `.\scripts\start-demo.ps1 -CheckOnly -EspIp <IP ESP32>`
   Script in IP LAN đúng của laptop (bỏ qua card mạng ảo VMware/Hyper-V) để điền vào `secrets.h` và `local.properties`.
3. Bật tất cả: `$env:PBL4_DEVICE_KEY = "<device key>"` rồi `.\scripts\start-demo.ps1 -EspIp <IP ESP32>`
   Mỗi dịch vụ mở 1 cửa sổ "PBL4 ...". Thêm `-WithPredict` nếu cần luồng chụp tay / upload từ app, `-Webcam` để thử bằng webcam laptop.
4. Lần đầu với DB mới: nhập đủ 30 món với đúng mã label: `cd AI\ai-service; python seed_foods.py --email <ADMIN_EMAIL>`

Chạy tay từng phần:

| Phần | Lệnh | Kiểm tra |
|---|---|---|
| Server | `cd Server; go run ./cmd/api` | `http://localhost:8080/health` |
| AI stream | `cd AI\ai-service; python demo_web.py --source http://<IP>:81/stream --open` | `http://127.0.0.1:8002` |
| AI cho Go (chụp tay) | `cd AI\ai-service; python server.py --host 127.0.0.1` | `http://localhost:8001/health` |
| Web admin | `cd Web; npm install; npm run dev` | `http://localhost:8000` |
| Thử model 1 ảnh | `cd AI\ai-service; python main.py --image <ảnh>` | in top-5 |

## Test

| Phần | Lệnh |
|---|---|
| Server | `cd Server; go test ./...` |
| AI | `cd AI\ai-service; python test_server.py; python test_reporter.py` |
| Web | `cd Web; npm run lint; npm run build` |
| App | `cd Mobile; .\gradlew test` |

GitHub Actions (`.github/workflows/ci.yml`) chạy test Server, AI, Web cho mỗi Pull Request.

## Quy ước làm việc

- Mỗi việc 1 branch từ `main` → commit → push → mở Pull Request → merge. Không `git push --force` lên `main`.
- Không commit: `.env`, `secrets.h`, `local.properties`, model `*.onnx`/`*.pth`, file `*.zip`.
- Mã món (label) là chữ thường không dấu nối `_`, ví dụ `bun_bo_hue`; phải khớp cột Label của món trên web admin. Danh sách 30 mã: `cd AI\ai-service; python labels_map.py`.
