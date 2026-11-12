// MẪU cấu hình bí mật cho firmware. KHÔNG điền giá trị thật vào file này.
//
// Cách dùng:
//   1. Chép file này thành secrets.h (cùng thư mục, cạnh esp32-cam.ino).
//   2. Điền giá trị thật vào secrets.h.
//   3. secrets.h nằm trong .gitignore nên không bị commit; kiểm tra bằng `git status`.
//
// Key bị lộ (lỡ commit, gửi nhầm): vào web admin, mục Thiết bị, bấm "Tạo lại key"
// (POST /api/v1/devices/:id/rotate-key), key cũ hết hiệu lực ngay; dán key mới vào secrets.h rồi nạp lại.
#pragma once

// WiFi mà ESP32 kết nối (thường là hotspot điện thoại khi demo)
#define WIFI_SSID     ""
#define WIFI_PASSWORD ""

// Địa chỉ backend Go: IP LAN của máy chạy Server, cùng WiFi với ESP32 (không dùng localhost)
#define SERVER_URL "http://192.168.1.10:8080"

// Device key: tạo thiết bị trên web admin (Thiết bị > Thêm) hoặc app, key chỉ hiện 1 lần lúc tạo
#define DEVICE_KEY ""
