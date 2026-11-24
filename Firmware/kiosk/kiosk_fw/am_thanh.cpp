// GIAI DOAN 2 - loa. Dua tren T4b (kiosk/test/t4b_loa_chan_doan): STEREO cung 1 mau ra 2 kenh (MAX98357 chon kenh
// nao cung co tieng), 16 kHz 16 bit. Chi bien dich san, CHUA chay tren bo (loa dang ro do tiep xuc, chan chua chot).
#include "am_thanh.h"
#include <Arduino.h>
#include <ESP_I2S.h>
#include <LittleFS.h>
#include <math.h>
#include "cau_hinh.h"

#define AM_TAN_SO_MAU 16000
#define AM_BIEN_DO 8000  // ~25% (T4b dung 16000 de chan doan)

struct LenhAm {
  uint8_t loai;  // 1 tieng, 2 wav
  uint16_t hz, ms;
  char duong[40];
};

static I2SClass i2s;
static QueueHandle_t qAm = nullptr;
static bool bat = false;

bool am_bat() { return bat; }

static void phat_tieng(uint16_t hz, uint16_t ms) {
  static int16_t buf[256 * 2];  // stereo
  const uint32_t tong = (uint32_t)AM_TAN_SO_MAU * ms / 1000;
  uint32_t i = 0;
  while (i < tong) {
    int n = 0;
    for (; n < 256 && i < tong; n++, i++) {
      // vao / ra 5 ms de khong nghe "tach"
      float bao = fminf(1.0f, fminf((float)i, (float)(tong - i)) / (AM_TAN_SO_MAU * 0.005f));
      int16_t v = hz ? (int16_t)(AM_BIEN_DO * bao * sinf(2 * (float)M_PI * hz * i / AM_TAN_SO_MAU)) : 0;
      buf[2 * n] = buf[2 * n + 1] = v;
    }
    i2s.write((uint8_t *)buf, n * 4);
  }
}

static void phat_wav(const char *duong) {
  File f = LittleFS.open(duong, "r");
  if (!f || f.size() <= 44) {
    Serial.printf("LOA: khong mo duoc %s\n", duong);
    return;
  }
  Serial.printf("LOA: doc %s\n", duong);
  f.seek(44);  // header WAV PCM 16 bit mono 16 kHz do tao_am_ten_mon.py tao
  static int16_t in[256], out[512];
  int n;
  while ((n = f.read((uint8_t *)in, sizeof(in)) / 2) > 0) {
    for (int k = 0; k < n; k++) out[2 * k] = out[2 * k + 1] = in[k];
    i2s.write((uint8_t *)out, n * 4);
  }
  f.close();
}

static void loa_task(void *) {
  LenhAm l;
  for (;;) {
    if (xQueueReceive(qAm, &l, portMAX_DELAY) != pdTRUE) continue;
    if (l.loai == 1) phat_tieng(l.hz, l.ms);
    else phat_wav(l.duong);
    phat_tieng(0, 30);  // dem im: ket thuc bang so 0, loa khong ro
  }
}

bool am_khoi_tao() {
#if LOA_BCLK >= 0 && LOA_LRC >= 0 && LOA_DIN >= 0
  i2s.setPins(LOA_BCLK, LOA_LRC, LOA_DIN);
  if (!i2s.begin(I2S_MODE_STD, AM_TAN_SO_MAU, I2S_DATA_BIT_WIDTH_16BIT, I2S_SLOT_MODE_STEREO)) {
    Serial.println("LOA: I2S begin LOI");
    return false;
  }
  qAm = xQueueCreate(12, sizeof(LenhAm));
  xTaskCreatePinnedToCore(loa_task, "loa", 4096, nullptr, 2, nullptr, 0);
  bat = true;
  Serial.printf("LOA: bat (BCLK %d, LRC %d, DIN %d)\n", LOA_BCLK, LOA_LRC, LOA_DIN);
  return true;
#else
  Serial.println("LOA: tat (chan LOA_* = -1 trong cau_hinh.h)");
  return false;
#endif
}

void am_tieng(uint16_t hz, uint16_t ms) {
  if (!bat) return;
  LenhAm l = {1, hz, ms, ""};
  xQueueSend(qAm, &l, 0);
}

void am_wav(const char *duong) {
  if (!bat) return;
  LenhAm l = {2, 0, 0, ""};
  strlcpy(l.duong, duong, sizeof(l.duong));
  xQueueSend(qAm, &l, 0);
}

void am_doc_mon(const char *ma) {
  if (!ma || !ma[0]) return;
  char duong[sizeof(LenhAm::duong)];
  const int n = snprintf(duong, sizeof(duong), "/am/%s.wav", ma);
  if (n > 0 && n < (int)sizeof(duong)) am_wav(duong);
}

// Bang su kien -> tieng bao ngan; ten mon duoc xep rieng qua am_doc_mon().
// Tao bang song sin trong code (khong dung am thanh tai tren mang). Moi tieng < 0,5 s.
//   Chot mon      : 2 not DI LEN  880 -> 1320 Hz (vui, "xong")
//   Chua ro       : 2 not DI XUONG 660 -> 440 Hz ("chua duoc")
//   Mat ket noi   : 3 tieng tram ngan 330 Hz ("loi")
//   Bam           : 1 tieng "tich" 1000 Hz 40 ms (chua dung)
void am_su_kien(AmSuKien sk) {
  if (!bat) return;
  switch (sk) {
    case AM_CHOT_MON: am_tieng(880, 90); am_tieng(1320, 150); break;
    case AM_CHUA_RO: am_tieng(660, 120); am_tieng(440, 200); break;
    case AM_MAT_KET_NOI:
      for (int i = 0; i < 3; i++) am_tieng(330, 100);
      break;
    case AM_BAM: am_tieng(1000, 40); break;
    default: break;
  }
}
