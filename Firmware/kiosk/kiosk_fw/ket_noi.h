// Task mang (loi 0): WiFi (tu ket noi lai), heartbeat, kiem server con song, luong quet scan-start -> me/latest.
// Giao dien (loi 1) chi goi kn_gui_lenh() va kn_nhan() - khong bao gio cho mang.
#pragma once
#include <stdint.h>
#include "su_kien.h"

void kn_khoi_tao();                    // tao hang doi + task mang (goi 1 lan trong setup, sau pc_khoi_tao)
bool kn_gui_lenh(LenhMang l);          // giao dien -> mang (khong chan)
bool kn_nhan(SuKien &sk);              // mang -> giao dien (khong chan); true = co su kien
bool kn_co_secrets();                  // da co secrets.h chua (chua co = WiFi/key gia)
void kn_log(const char *fmt, ...);     // in Serial an toan tu task mang (tam dung khi dang chup man)
