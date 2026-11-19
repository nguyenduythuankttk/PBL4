// Sticker 30 mon: file /mon/<ma>.bin trong LittleFS (cong-cu/tao_littlefs.py), doc vao PSRAM khi can.
// Chi goi tu task giao dien (LVGL). Khong co file -> tra nullptr: giao dien de trong cho sticker, KHONG ve thay.
#pragma once
#include <lvgl.h>

void st_khoi_tao();                         // gan LittleFS (goi trong setup, truoc kn_khoi_tao)
const lv_image_dsc_t *st_lay(const char *ma);
int st_so_file();                           // so sticker co trong /mon (in luc khoi dong)
