// K-4: camera OV2640 tren kiosk (chan ESP32-S3-EYE). CHI goi tu task mang (ket_noi.cpp).
// Chi bat camera khi DANG QUET: cam_bat() luc bat dau, cam_tat() khi xong -> camera nguoi, khong ton PSRAM khi ranh.
// Bo khong co chan PWDN (PWDN_GPIO_NUM -1 trong camera_pins.h ESP32S3_EYE) -> tat bang esp_camera_deinit()
// (ngat XCLK + giai phong bo dem). Phuong an phu: standby qua SCCB (OV2640 COM2 bit 4) - chua dung, xem bao cao dem 19/11.
// DANG TAT: CAMERA_BAT 0 trong cau_hinh.h (camera chua thay tren bo 18-19/11).
#pragma once
#include <stddef.h>
#include <stdint.h>

bool cam_bat();                                    // init VGA JPEG, XCLK 20 MHz, 2 bo dem PSRAM, lay khung moi nhat
void cam_tat();
bool cam_dang_bat();
// Chup 1 khung moi nhat va goi 'gui' voi du lieu JPEG (con tro hop le trong luc goi). Tra ma cua 'gui', hoac <= -100 neu loi.
int cam_chup_va(int (*gui)(const uint8_t *jpg, size_t n));
const char *cam_ten_cam_bien();                    // "OV2640" / "OV5640" / "khac" / "-"
