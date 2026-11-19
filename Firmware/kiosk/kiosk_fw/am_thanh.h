// GIAI DOAN 2 - LOA MAX98357 (I2S). DANG TAT: chan LOA_* = -1 trong cau_hinh.h (T4 chua dat, chan chua chot).
// Phat am thanh trong task rieng (loi 0) -> khong lam dung man. Tat thi moi ham la "khong lam gi".
// Am thanh: TIENG BAO NGAN tao bang song sin (nguoi dung chot 19/11). Doc ten mon 3 thu tieng: CHUA lam.
#pragma once
#include <stdint.h>

enum AmSuKien : uint8_t { AM_CHOT_MON = 1, AM_CHUA_RO, AM_MAT_KET_NOI, AM_BAM };

bool am_khoi_tao();                         // false = loa dang tat (chan -1) hoac loi I2S
bool am_bat();                              // loa co dang bat khong
void am_tieng(uint16_t hz, uint16_t ms);    // xep 1 tieng (sin) vao hang doi phat
void am_wav(const char *duong);             // xep file WAV (PCM 16 bit mono, LittleFS) vao hang doi phat
void am_su_kien(AmSuKien sk);               // giao dien goi theo su kien; bang su kien -> am thanh: am_thanh.cpp (TRONG)
