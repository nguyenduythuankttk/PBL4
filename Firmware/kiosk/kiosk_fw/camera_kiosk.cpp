#include "camera_kiosk.h"
#include <Arduino.h>
#include "cau_hinh.h"
#include "ket_noi.h"

#if CAMERA_BAT
#include "esp_camera.h"

static bool bat = false;
static uint16_t pid = 0;

bool cam_bat() {
  if (bat) return true;
  const uint32_t t0 = millis();
  camera_config_t c = {};
  c.pin_pwdn = -1;  // bo khong noi chan PWDN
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
  c.ledc_timer = LEDC_TIMER_1;      // TIMER_0 / CHANNEL_0 de danh cho viec khac (den khay GD3)
  c.ledc_channel = LEDC_CHANNEL_1;
  c.pixel_format = PIXFORMAT_JPEG;
  c.frame_size = FRAMESIZE_VGA;     // 640x480 (AI resize ve 256 roi crop 224)
  c.jpeg_quality = CAMERA_JPEG_Q;
  c.fb_count = 2;
  c.fb_location = CAMERA_FB_IN_PSRAM;
  c.grab_mode = CAMERA_GRAB_LATEST; // luon lay khung moi nhat (bo khung cu trong hang doi)
  esp_err_t e = esp_camera_init(&c);
  if (e != ESP_OK) {
    kn_log("CAMERA: init loi 0x%x (0x106 = khong thay cam bien: kiem cap / chot khe)", (unsigned)e);
    return false;
  }
  sensor_t *s = esp_camera_sensor_get();
  pid = s ? s->id.PID : 0;
  // 2 khung dau sau khi bat thuong toi / sai mau (cam bien chua kip tu chinh sang): bo di
  for (int i = 0; i < 2; i++) {
    camera_fb_t *fb = esp_camera_fb_get();
    if (fb) esp_camera_fb_return(fb);
  }
  bat = true;
  kn_log("CAMERA: bat %s (PID 0x%X) sau %lu ms", cam_ten_cam_bien(), pid, (unsigned long)(millis() - t0));
  return true;
}

void cam_tat() {
  if (!bat) return;
  esp_camera_deinit();
  bat = false;
  kn_log("CAMERA: tat");
}

bool cam_dang_bat() { return bat; }

int cam_chup_va(int (*gui)(const uint8_t *, size_t)) {
  if (!bat) return -100;
  camera_fb_t *fb = esp_camera_fb_get();
  if (!fb) return -101;
  int ma = gui(fb->buf, fb->len);
  esp_camera_fb_return(fb);
  return ma;
}

const char *cam_ten_cam_bien() {
  if (!bat && !pid) return "-";
  return pid == OV2640_PID ? "OV2640" : pid == OV5640_PID ? "OV5640" : "khac";
}

#else  // CAMERA_BAT 0: moi ham khong lam gi
bool cam_bat() { return false; }
void cam_tat() {}
bool cam_dang_bat() { return false; }
int cam_chup_va(int (*)(const uint8_t *, size_t)) { return -100; }
const char *cam_ten_cam_bien() { return "-"; }
#endif
