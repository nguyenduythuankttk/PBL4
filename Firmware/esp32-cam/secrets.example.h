// Chép file này thành secrets.h (đã có trong .gitignore, KHÔNG commit) rồi điền giá trị thật.
#pragma once

// WiFi mà ESP32 vào (hotspot của nhóm, có mật khẩu)
const char *ssid = "";
const char *password = "";

// Máy chạy Server Go, cùng WiFi với ESP32
const char *serverUrl = "http://192.168.1.10:8080";

// Web admin > Thiết bị ESP > Thêm thiết bị (hoặc "Tạo lại khoá"): key chỉ hiện 1 lần
const char *deviceKey = "";
