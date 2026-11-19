// MAU - gia tri gia. Chep file nay thanh secrets.h (cung thu muc kiosk_fw) roi dien gia tri that.
// secrets.h KHONG dua len git, KHONG gui qua Zalo / chat, KHONG chup man hinh khi dang mo.
// Chua co secrets.h: firmware van bien dich, dung gia tri gia o day -> khong vao duoc WiFi -> man Mat ket noi
// (lenh Serial 'o' bat che do gia lap de thu giao dien khong can mang).
#pragma once
#define WIFI_SSID "TEN_WIFI"
#define WIFI_PASSWORD "MAT_KHAU_WIFI"
// IP LAN cua may chay server Go (cung WiFi voi kiosk), cong 8080, KHONG co dau / o cuoi. Chi ho tro http://
#define SERVER_URL "http://192.168.1.94:8080"
// Device key cua thiet bi kiosk (web admin > Thiet bi; hoac POST /admin/devices/:id/rotate-key) - hien 1 lan khi tao
#define DEVICE_KEY "DAN_DEVICE_KEY_VAO_DAY"
