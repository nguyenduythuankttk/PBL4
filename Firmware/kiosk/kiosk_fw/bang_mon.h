// Bang food_id -> label (ma mon AI, vd "bun_bo_hue") lay tu GET /api/v1/foods, luu LittleFS.
// Scan tra ve chi co food_id + food_name (chua co "label" toi khi server lam N2) -> firmware tu doi food_id ra label
// de tim sticker va ten 3 ngon ngu.
#pragma once

void bm_doc_luu();               // doc bang da luu (LittleFS /bang_mon.txt) - goi luc khoi dong, khong can mang
bool bm_tai_tu_server();         // GET /foods lap trang theo total, chi giu food_id + label; dung -> ghi LittleFS
const char *bm_label(int foodId);  // nullptr neu khong co trong bang
int bm_so_mon();
