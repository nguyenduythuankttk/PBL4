// BAN PHUONG AN B (19/11): BCLK 3, LRC 43, DIN 2 - chep tu kiosk/test/t4b_loa_chan_doan (BCLK 1, LRC 38).
// T4b - CHAN DOAN loa MAX98357 (I2S). Viet 17/11/2026 khi T4 im lang. KHONG thay T4: chi de do loi.
// Khac T4 o 3 cho:
//   1. STEREO, cung 1 mau ra ca kenh TRAI va PHAI -> module chon kenh nao (chan SD) cung co tieng.
//      (T4 dung MONO: thu vien ESP_I2S tren ESP32-S3 chi gui kenh TRAI, kenh PHAI = 0.)
//   2. Bien do 16000/32767 (~50%), T4 la 3000 (~9%).
//   3. In so byte i2s.write() gui duoc va thoi gian moi vong: dung ~365440 byte, ~5710 ms
//      (3 bip ~0,7 giay roi IM 5 giay)
//      nghia la ESP32 dang day du lieu ra chan DIN dung nhip 16 kHz.
// Noi day giong T4: LRC -> 38, BCLK -> 1, DIN -> 2, VIN -> 5V, GND. LED "IO2" tren bo nam chung chan DIN.
#include <ESP_I2S.h>

#define I2S_BCLK 3
#define I2S_LRC 43
#define I2S_DIN 2

I2SClass i2s;
const int SR = 16000;
const int16_t AMP = 16000;
int16_t buf[512];  // 256 khung x 2 kenh
size_t tong = 0;

void phat(float f, int ms, int16_t amp) {  // amp = 0 la im lang
  int n = SR * ms / 1000;
  float ph = 0, d = 2 * PI * f / SR;
  while (n > 0) {
    int k = min(n, 256);
    for (int j = 0; j < k; j++) {
      int16_t s = amp ? (int16_t)(amp * sinf(ph)) : 0;
      buf[2 * j] = s;      // kenh trai
      buf[2 * j + 1] = s;  // kenh phai
      ph += d;
      if (ph > 2 * PI) ph -= 2 * PI;
    }
    tong += i2s.write((uint8_t *)buf, k * 2 * sizeof(int16_t));
    n -= k;
  }
}

void setup() {
  Serial.begin(115200);
  delay(800);
  i2s.setPins(I2S_BCLK, I2S_LRC, I2S_DIN);
  if (!i2s.begin(I2S_MODE_STD, SR, I2S_DATA_BIT_WIDTH_16BIT, I2S_SLOT_MODE_STEREO)) {
    Serial.println("I2S begin LOI");
    while (true) delay(1000);
  }
  Serial.println("T4b: STEREO, bien do 16000. Nghe 3 tieng bip tang dan, roi im 5 giay, lap lai");
}

void loop() {
  static uint32_t vong = 0;
  uint32_t t = millis();
  tong = 0;
  phat(660, 150, AMP);
  phat(0, 80, 0);
  phat(880, 150, AMP);
  phat(0, 80, 0);
  phat(1320, 250, AMP);
  phat(0, 5000, 0);  // im 5 giay (nguoi dung yeu cau 17/11) de phan biet bip voi tieng re
  Serial.printf("vong %u: gui %u byte (mong doi 365440), mat %lu ms (mong doi ~5710)\n",
                (unsigned)vong++, (unsigned)tong, (unsigned long)(millis() - t));
}
