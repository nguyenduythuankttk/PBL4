// Quet I2C (SCCB) camera voi nhieu BO CHAN pho bien cua bo ESP32-S3 - viet 19/11/2026 khi 4 lan khong thay camera.
// Moi bo: (1) do muc SDA/SCL khi keo len noi bo (LOW = co gi giu duong), (2) bat XCLK 20 MHz o chan XCLK cua bo do,
// (3) quet dia chi I2C 0x08-0x77 (OV2640 = 0x30, OV5640/OV3660 = 0x3C), (4) doc ma cam bien neu thay.
// Thu ngan (~0,3 s / bo), tra chan ve INPUT sau moi bo. Lenh Serial: 'a' quet lai.
#include <Wire.h>

struct Bo {
  const char *ten;
  int sda, scl, xclk;
};
static const Bo BO[] = {
    {"ESP32-S3-EYE / Freenove / N16R8 CAM (dang dung)", 4, 5, 15},
    {"Seeed XIAO ESP32S3 Sense", 40, 39, 10},
    {"Espressif ESP32-S3 CAM LCD", 17, 18, 40},
    {"S3-EYE dao SDA<->SCL (phong noi nham)", 5, 4, 15},
};

static void quet(const Bo &b) {
  Serial.printf("\n--- %s: SDA %d, SCL %d, XCLK %d\n", b.ten, b.sda, b.scl, b.xclk);
  pinMode(b.sda, INPUT_PULLUP);
  pinMode(b.scl, INPUT_PULLUP);
  delay(5);
  Serial.printf("  muc keo len: SDA=%s SCL=%s\n", digitalRead(b.sda) ? "HIGH" : "LOW!", digitalRead(b.scl) ? "HIGH" : "LOW!");
  ledcAttach(b.xclk, 20000000, 1);
  ledcWrite(b.xclk, 1);
  delay(30);
  Wire.begin(b.sda, b.scl, 100000);
  int n = 0;
  for (uint8_t a = 0x08; a < 0x78; a++) {
    Wire.beginTransmission(a);
    if (Wire.endTransmission() == 0) {
      Serial.printf("  THAY dia chi 0x%02X%s\n", a, a == 0x30 ? " (OV2640?)" : a == 0x3C ? " (OV5640/OV3660?)" : "");
      n++;
    }
  }
  if (n) {  // doc ma OV2640: bank sensor (0xFF=1), PIDH 0x0A, PIDL 0x0B
    Wire.beginTransmission(0x30); Wire.write(0xFF); Wire.write(0x01); Wire.endTransmission();
    for (uint8_t r : {(uint8_t)0x0A, (uint8_t)0x0B}) {
      Wire.beginTransmission(0x30); Wire.write(r); Wire.endTransmission(true);
      Serial.printf("  0x30 reg 0x%02X = 0x%02X\n", r, Wire.requestFrom(0x30, 1) == 1 ? Wire.read() : 0xEE);
    }
  }
  Serial.printf("  KQ: %d thiet bi\n", n);
  Wire.end();
  ledcDetach(b.xclk);
  pinMode(b.xclk, INPUT);
  pinMode(b.sda, INPUT);
  pinMode(b.scl, INPUT);
}

static void quet_het() {
  Serial.println("\n=== QUET CHAN CAMERA ===");
  pinMode(41, OUTPUT);  // CS man: giu cao de man bo qua tin hieu tren cac chan dung chung
  digitalWrite(41, HIGH);
  for (const Bo &b : BO) quet(b);
  Serial.println("=== HET ===");
}

void setup() {
  Serial.begin(115200);
  delay(1500);
  quet_het();
}

void loop() {
  while (Serial.available())
    if (Serial.read() == 'a') quet_het();
  delay(5);
}
