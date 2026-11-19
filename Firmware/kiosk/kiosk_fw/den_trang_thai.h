// K-8: LED RGB tren bo (GPIO 48, loai WS2812) doi mau theo man dang hien. Goi den_cap_nhat() moi vong loop().
// Cong tac: DEN_TRANG_THAI_BAT trong cau_hinh.h (dang 0 = tat). Dung rgbLedWrite() cua esp32 core 3.3.12.
// Xung dot: phuong an chan loa A dung chan 48 -> khong dung duoc den nay (phuong an B khuyen dung khong dung 48).
#pragma once
#include "giao_dien.h"

void den_cap_nhat(ManId man);
