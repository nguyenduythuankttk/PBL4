// Lop phan cung: man ST7789 + cam ung XPT2046 chung 1 bus SPI, noi vao LVGL 9.
#pragma once
#include <Arduino.h>
#include <lvgl.h>

void pc_khoi_tao();                 // man + cam ung + LVGL (goi 1 lan trong setup)
uint32_t pc_so_khung();             // so khung da ve xong tu luc khoi dong (dung do khung/giay)
uint32_t pc_us_day_ra_man();        // tong micro giay da dung de day du lieu ra man qua SPI
void pc_chup_man(const char *ten);  // chup man dang hien, gui RGB565 qua Serial (cong-cu/chup_man.py nhan)
void pc_in_bo_nho();                // in RAM trong / PSRAM con trong
bool pc_dang_chup();                // dang gui anh chup qua Serial (task mang tam ngung in log)
