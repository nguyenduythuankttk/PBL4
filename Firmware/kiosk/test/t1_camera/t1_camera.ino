// T1 - Camera tren bo ESP32-S3 (chan ESP32-S3-EYE) + do goc nhin cho vo kiosk v2. Viet 18/11, sua 19/11 cho OV2640
// (nguoi dung doi OV5640 -> OV2640 vi OV5640 qua nong). Nhan ca 2 loai, in ten cam bien.
// KHONG can WiFi: anh JPEG gui qua cong USB (COM7, CDCOnBoot=cdc), cong-cu/chup_cam.py luu file .jpg.
// Nap: SK=../test/t1_camera CDC=cdc bash nap.sh COM7  (thu muc cong-cu)
// Huong dan do: kiosk/firmware-kiosk/HUONG-DAN-DO-T1.md
//
// Lenh Serial (go 1 ky tu):
//   c  chup 1 anh, gui qua Serial: "\nJPG <so_byte> <crc32 hex> <rong> <cao>\n" + du lieu + "\nENDJPG\n"
//   f  doi kich thuoc khung vong: XGA 1024x768 -> SVGA 800x600 -> VGA 640x480 -> UXGA 1600x1200 (deu 4:3, cung goc nhin)
//   v  lat doc   h  lat ngang   i  in thong tin   d  do lai chan SCCB + khoi tao lai camera
//   t  do khung/giay + co JPEG o VGA (lay 40 khung, khong gui anh)
#include <driver/gpio.h>
#include "esp_camera.h"

// Chan ESP32-S3-EYE (Firmware/esp32-cam/camera_pins.h, CAMERA_MODEL_ESP32S3_EYE)
#define CAM_XCLK 15
#define CAM_SDA 4
#define CAM_SCL 5
static const int CAM_D[8] = {11, 9, 8, 10, 12, 18, 17, 16};
#define CAM_VSYNC 6
#define CAM_HREF 7
#define CAM_PCLK 13

static const framesize_t CO[] = {FRAMESIZE_XGA, FRAMESIZE_SVGA, FRAMESIZE_VGA, FRAMESIZE_UXGA};
static const char *const TEN_CO[] = {"XGA 1024x768", "SVGA 800x600", "VGA 640x480", "UXGA 1600x1200"};
static int co = 0;
static bool coCam = false;

static uint32_t crc32(const uint8_t *d, size_t n) {
  uint32_t c = 0xFFFFFFFF;
  for (size_t i = 0; i < n; i++) {
    c ^= d[i];
    for (int k = 0; k < 8; k++) c = (c >> 1) ^ (0xEDB88320 & (0 - (c & 1)));
  }
  return ~c;
}

// Muc chan SCCB khi keo len noi bo: LOW = co gi do giu duong xuong (cap cam nguoc / chap), HIGH = binh thuong
static void do_chan_sccb() {
  pinMode(CAM_SDA, INPUT_PULLUP);
  pinMode(CAM_SCL, INPUT_PULLUP);
  delay(5);
  Serial.printf("Chan SCCB (keo len noi bo): SDA(4)=%s SCL(5)=%s\n", digitalRead(CAM_SDA) ? "HIGH" : "LOW (bi giu xuong!)",
                digitalRead(CAM_SCL) ? "HIGH" : "LOW (bi giu xuong!)");
}

static bool khoi_tao() {
  if (coCam) {
    esp_camera_deinit();
    coCam = false;
  }
  camera_config_t c = {};
  c.pin_pwdn = -1;
  c.pin_reset = -1;
  c.pin_xclk = CAM_XCLK;
  c.pin_sccb_sda = CAM_SDA;
  c.pin_sccb_scl = CAM_SCL;
  c.pin_d0 = CAM_D[0]; c.pin_d1 = CAM_D[1]; c.pin_d2 = CAM_D[2]; c.pin_d3 = CAM_D[3];
  c.pin_d4 = CAM_D[4]; c.pin_d5 = CAM_D[5]; c.pin_d6 = CAM_D[6]; c.pin_d7 = CAM_D[7];
  c.pin_vsync = CAM_VSYNC;
  c.pin_href = CAM_HREF;
  c.pin_pclk = CAM_PCLK;
  c.xclk_freq_hz = 20000000;
  c.ledc_timer = LEDC_TIMER_0;
  c.ledc_channel = LEDC_CHANNEL_0;
  c.pixel_format = PIXFORMAT_JPEG;
  c.frame_size = FRAMESIZE_UXGA;  // cap bo dem cho khung lon nhat se dung (OV2640: UXGA 1600x1200 la toi da)
  c.jpeg_quality = 10;
  c.fb_count = 2;
  c.fb_location = CAMERA_FB_IN_PSRAM;
  c.grab_mode = CAMERA_GRAB_LATEST;
  esp_err_t e = esp_camera_init(&c);
  if (e != ESP_OK) {
    Serial.printf("CAMERA LOI: esp_camera_init 0x%x. Kiem: cap cam dung chieu (tiep diem up xuong bo?), chot khe da dong,\n"
                  "  cap cam het co (khong lech). 0x106 = khong cam bien nao tra loi. 0x105 = loi I2C.\n",
                  (unsigned)e);
    return false;
  }
  coCam = true;
  sensor_t *s = esp_camera_sensor_get();
  s->set_framesize(s, CO[co]);
  Serial.printf("CAMERA OK: ma cam bien 0x%04X (%s), khung %s\n", s->id.PID, s->id.PID == OV2640_PID ? "OV2640" : s->id.PID == OV3660_PID ? "OV3660" : s->id.PID == OV5640_PID ? "OV5640" : "LOAI KHAC",
                TEN_CO[co]);
  return true;
}

static void chup() {
  if (!coCam) {
    Serial.println("CHUA CO CAMERA (go d de thu lai)");
    return;
  }
  camera_fb_t *fb = esp_camera_fb_get();  // bo khung cu trong bo dem
  if (fb) esp_camera_fb_return(fb);
  fb = esp_camera_fb_get();
  if (!fb) {
    Serial.println("CHUP LOI: khong lay duoc khung");
    return;
  }
  Serial.printf("\nJPG %u %08lx %u %u\n", (unsigned)fb->len, (unsigned long)crc32(fb->buf, fb->len), fb->width, fb->height);
  const uint8_t *p = fb->buf;
  size_t con = fb->len;
  while (con) {
    size_t k = con > 4096 ? 4096 : con;
    Serial.write(p, k);
    p += k;
    con -= k;
  }
  Serial.flush();
  Serial.println("\nENDJPG");
  esp_camera_fb_return(fb);
}

void setup() {
  Serial.begin(115200);
  delay(1500);
  Serial.printf("\n=== T1 camera: chip %s, PSRAM %u KB ===\n", ESP.getChipModel(), (unsigned)(ESP.getPsramSize() / 1024));
  do_chan_sccb();
  khoi_tao();
}

void loop() {
  while (Serial.available()) {
    char k = Serial.read();
    sensor_t *s = coCam ? esp_camera_sensor_get() : nullptr;
    if (k == 'c') chup();
    else if (k == 'f' && s) {
      co = (co + 1) % 4;
      s->set_framesize(s, CO[co]);
      Serial.printf("KHUNG %s\n", TEN_CO[co]);
    } else if (k == 'v' && s) {
      static int vf = 0;
      s->set_vflip(s, vf ^= 1);
      Serial.printf("LAT DOC %d\n", vf);
    } else if (k == 'h' && s) {
      static int hm = 0;
      s->set_hmirror(s, hm ^= 1);
      Serial.printf("LAT NGANG %d\n", hm);
    } else if (k == 'i') {
      Serial.printf("camera %s, khung %s, PSRAM con %u KB\n", coCam ? "OK" : "CHUA CO", TEN_CO[co], (unsigned)(ESP.getFreePsram() / 1024));
    } else if (k == 't' && s) {  // do toc do o VGA (giong firmware kiosk K-4)
      s->set_framesize(s, FRAMESIZE_VGA);
      delay(300);
      camera_fb_t *fb;
      for (int i = 0; i < 3; i++) if ((fb = esp_camera_fb_get())) esp_camera_fb_return(fb);  // bo khung cu
      uint32_t t0 = millis(), tong = 0, nho = UINT32_MAX, lon = 0;
      int n = 0;
      for (; n < 40; n++) {
        if (!(fb = esp_camera_fb_get())) break;
        tong += fb->len; nho = min(nho, (uint32_t)fb->len); lon = max(lon, (uint32_t)fb->len);
        esp_camera_fb_return(fb);
      }
      uint32_t ms = millis() - t0;
      Serial.printf("DO VGA q10: %d khung / %lu ms = %.1f khung/giay | JPEG TB %lu byte (nho %lu, lon %lu)\n", n,
                    (unsigned long)ms, ms ? n * 1000.0f / ms : 0.0f, (unsigned long)(n ? tong / n : 0), (unsigned long)nho,
                    (unsigned long)lon);
      s->set_framesize(s, CO[co]);
    } else if (k == 'd') {
      do_chan_sccb();
      khoi_tao();
    }
  }
  delay(5);
}
