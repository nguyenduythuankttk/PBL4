// Kiem phan cung DANG CAM tren bo kiosk (khong doan): viet 18/11/2026.
// Do duoc bang dien:
//   - Cam ung XPT2046: thu 2 cach noi (BUS_RIENG: SCK 1, MOSI 38 | BUS_CHUNG: SCK 21, MOSI 47; ca 2: MISO 42, CS 39).
//     Cach do: doc chip voi MISO keo LEN roi keo XUONG. Khong co chip -> doc ra 4095 (keo len) / 0 (keo xuong).
//     Co chip -> chip tu lai duong MISO -> 2 lan doc giong nhau, khong phai 4095/0.
//   - Camera (chan ESP32-S3-EYE): esp_camera_init + doc ma cam bien (OV5640 = 0x5640) + chup thu 1 khung.
//   - Nut GPIO 14 (INPUT_PULLUP): in moi lan doi muc. Khong phan biet duoc "chua noi" voi "noi nhung chua bam".
// KHONG do duoc bang dien: man ST7789 (khong noi SDO), loa MAX98357 (chi nhan tin hieu). Ghi ro trong bao cao.
// Lenh Serial: 'a' do lai tat ca.
#include <SPI.h>
#include <driver/gpio.h>
#include <Wire.h>
#include "esp_camera.h"

#define T_MISO 42
#define T_CS 39
#define TFT_CS 41
#define TFT_DC 40
#define NUT 14

static SPIClass spiT(HSPI);

static uint16_t xpt_doc(uint8_t lenh) {
  spiT.beginTransaction(SPISettings(500000, MSBFIRST, SPI_MODE0));
  digitalWrite(T_CS, LOW);
  spiT.transfer(lenh);
  uint16_t v = spiT.transfer16(0) >> 3;
  digitalWrite(T_CS, HIGH);
  spiT.endTransaction();
  return v & 0x0FFF;
}

// Tra ve so lenh (trong 4) ma chip co tra loi o ca 2 che do keo
static int thu_cam_ung(const char *ten, int sck, int mosi) {
  static const uint8_t LENH[4] = {0x86 /* nhiet do */, 0xD0 /* X */, 0x90 /* Y */, 0xB0 /* Z1 */};
  spiT.begin(sck, T_MISO, mosi, -1);
  uint16_t len[4], xuong[4];
  gpio_pulldown_dis((gpio_num_t)T_MISO);
  gpio_pullup_en((gpio_num_t)T_MISO);
  delay(5);
  for (int i = 0; i < 4; i++) len[i] = xpt_doc(LENH[i]);
  gpio_pullup_dis((gpio_num_t)T_MISO);
  gpio_pulldown_en((gpio_num_t)T_MISO);
  delay(5);
  for (int i = 0; i < 4; i++) xuong[i] = xpt_doc(LENH[i]);
  gpio_pulldown_dis((gpio_num_t)T_MISO);
  spiT.end();
  // Chip tra loi that = cac lenh khac nhau cho ket qua khac nhau. MISO bi giu co dinh (khong co chip, hoac
  // chip khong nhan duoc xung SCK) -> 8 lan doc giong het nhau. (Lan do 1: tieu chi "khac 4095/0" sai o BUS_CHUNG.)
  int khac = 0;
  Serial.printf("  %s (SCK %d, MOSI %d): ", ten, sck, mosi);
  for (int i = 0; i < 4; i++) {
    Serial.printf("[%02X len=%u xuong=%u] ", LENH[i], len[i], xuong[i]);
    if (len[i] != len[0] || xuong[i] != len[0]) khac++;
  }
  Serial.printf("-> %s\n", khac ? "chip TRA LOI" : "khong tra loi (doc ra hang so)");
  return khac ? 4 : 0;
}

static const char *thu_camera() {
  static char kq[96];
  camera_config_t c = {};
  c.pin_pwdn = -1;
  c.pin_reset = -1;
  c.pin_xclk = 15;
  c.pin_sccb_sda = 4;
  c.pin_sccb_scl = 5;
  c.pin_d0 = 11; c.pin_d1 = 9; c.pin_d2 = 8; c.pin_d3 = 10;
  c.pin_d4 = 12; c.pin_d5 = 18; c.pin_d6 = 17; c.pin_d7 = 16;
  c.pin_vsync = 6;
  c.pin_href = 7;
  c.pin_pclk = 13;
  c.xclk_freq_hz = 20000000;
  c.ledc_timer = LEDC_TIMER_0;
  c.ledc_channel = LEDC_CHANNEL_0;
  c.pixel_format = PIXFORMAT_JPEG;
  c.frame_size = FRAMESIZE_VGA;
  c.jpeg_quality = 12;
  c.fb_count = 1;
  c.fb_location = CAMERA_FB_IN_PSRAM;
  c.grab_mode = CAMERA_GRAB_WHEN_EMPTY;
  esp_err_t e = esp_camera_init(&c);
  if (e != ESP_OK) {
    snprintf(kq, sizeof(kq), "KHONG (esp_camera_init loi 0x%x)", (unsigned)e);
    return kq;
  }
  sensor_t *s = esp_camera_sensor_get();
  unsigned pid = s ? s->id.PID : 0;
  camera_fb_t *fb = nullptr;
  for (int i = 0; i < 3 && !fb; i++) {  // khung dau co the hong
    fb = esp_camera_fb_get();
    if (fb && i < 2) { esp_camera_fb_return(fb); fb = nullptr; }
  }
  if (fb) {
    snprintf(kq, sizeof(kq), "CO (ma cam bien 0x%04X, khung %ux%u JPEG %u byte)", pid, fb->width, fb->height, (unsigned)fb->len);
    esp_camera_fb_return(fb);
  } else {
    snprintf(kq, sizeof(kq), "CO cam bien 0x%04X nhung KHONG lay duoc khung", pid);
  }
  esp_camera_deinit();
  return kq;
}

// Do SCCB (I2C) cua camera bang tay: bat xung XCLK 20 MHz o chan 15, quet dia chi, doc thanh ghi ma cam bien.
static void do_sccb() {
  ledcAttach(15, 20000000, 1);
  ledcWrite(15, 1);
  delay(50);
  Wire.begin(4, 5, 100000);
  Serial.print("SCCB (SDA 4, SCL 5) thay dia chi:");
  int n = 0;
  for (uint8_t a = 0x08; a < 0x78; a++) {
    Wire.beginTransmission(a);
    if (Wire.endTransmission() == 0) { Serial.printf(" 0x%02X", a); n++; }
  }
  Serial.printf(" (%d)\n", n);
  // OV5640 / OV3660: dia chi 0x3C, thanh ghi 16 bit 0x300A, 0x300B
  static const uint16_t R16[2] = {0x300A, 0x300B};
  for (uint16_t r : R16) {
    Wire.beginTransmission(0x3C);
    Wire.write(r >> 8); Wire.write(r & 0xFF);
    int e = Wire.endTransmission(true);
    int v = -1;
    if (e == 0 && Wire.requestFrom(0x3C, 1) == 1) v = Wire.read();
    Serial.printf("  0x3C reg 0x%04X = %d (loi ghi %d)\n", r, v, e);
  }
  // OV2640: dia chi 0x30, chon bank 1 (0xFF=1) roi doc 0x0A, 0x0B
  Wire.beginTransmission(0x30); Wire.write(0xFF); Wire.write(0x01);
  if (Wire.endTransmission() == 0) {
    static const uint8_t R8[2] = {0x0A, 0x0B};
    for (uint8_t r : R8) {
      Wire.beginTransmission(0x30); Wire.write(r); Wire.endTransmission(true);
      int v = Wire.requestFrom(0x30, 1) == 1 ? Wire.read() : -1;
      Serial.printf("  0x30 reg 0x%02X = %d\n", r, v);
    }
  }
  Wire.end();
  ledcDetach(15);
}

static void do_tat_ca() {
  Serial.println("\n=== KIEM PHAN CUNG DANG CAM ===");
  Serial.printf("Chip %s rev %d, flash %u MB, PSRAM %u KB\n", ESP.getChipModel(), ESP.getChipRevision(),
                (unsigned)(ESP.getFlashChipSize() >> 20), (unsigned)(ESP.getPsramSize() / 1024));
  Serial.println("Cam ung XPT2046:");
  int rieng = thu_cam_ung("BUS_RIENG", 1, 38);
  int chung = thu_cam_ung("BUS_CHUNG", 21, 47);
  Serial.printf("KQ cam_ung: BUS_RIENG=%s BUS_CHUNG=%s\n", rieng >= 2 ? "CO" : "KHONG", chung >= 2 ? "CO" : "KHONG");
  do_sccb();
  Serial.printf("KQ camera: %s\n", thu_camera());
  Serial.printf("KQ nut14: dang %s (INPUT_PULLUP; HIGH = chua bam hoac chua noi)\n", digitalRead(NUT) ? "HIGH" : "LOW");
  Serial.println("KQ man, loa: khong do duoc bang dien");
  Serial.println("=== HET ===");
}

void setup() {
  Serial.begin(115200);
  pinMode(TFT_CS, OUTPUT);
  digitalWrite(TFT_CS, HIGH);  // man bo qua moi tin hieu tren SCK/MOSI khi thu BUS_CHUNG
  pinMode(TFT_DC, OUTPUT);
  pinMode(T_CS, OUTPUT);
  digitalWrite(T_CS, HIGH);
  pinMode(NUT, INPUT_PULLUP);
  delay(1500);
  do_tat_ca();
}

void loop() {
  static int truoc = digitalRead(NUT);
  static uint32_t tDoi = 0;
  int v = digitalRead(NUT);
  if (v != truoc && millis() - tDoi > 30) {
    tDoi = millis();
    truoc = v;
    Serial.printf("NUT14 %s t=%lu\n", v == LOW ? "BAM" : "NHA", (unsigned long)millis());
  }
  while (Serial.available())
    if (Serial.read() == 'a') do_tat_ca();
  delay(2);
}
