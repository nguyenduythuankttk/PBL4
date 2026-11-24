#include "camera_kiosk.h"
#include <Arduino.h>
#include "cau_hinh.h"
#include "ket_noi.h"

#if CAMERA_BAT
#include "esp_camera.h"
#include <esp_heap_caps.h>
#include <freertos/semphr.h>
#include <jpeg_decoder.h>

static bool bat = false;
static uint16_t pid = 0;

static constexpr size_t JPEG_TOI_DA = 96 * 1024;
static constexpr size_t RGB565_BYTE = CAM_XEM_RONG * CAM_XEM_CAO * 2;
static SemaphoreHandle_t khoaXem;
static uint8_t *jpegMoi, *jpegDoc, *rgbXem[2];
static size_t jpegMoiN;
static unsigned oDangHien;

void cam_xem_khoi_tao() {
  khoaXem = xSemaphoreCreateMutex();
  if (!khoaXem) return;
  uint8_t *buf = static_cast<uint8_t *>(
      heap_caps_malloc(2 * JPEG_TOI_DA + 2 * RGB565_BYTE, MALLOC_CAP_SPIRAM | MALLOC_CAP_8BIT));
  if (!buf) {
    vSemaphoreDelete(khoaXem);
    khoaXem = nullptr;
    Serial.println("CAMERA: khong du PSRAM cho anh xem truc tiep");
    return;
  }
  jpegMoi = buf;
  jpegDoc = jpegMoi + JPEG_TOI_DA;
  rgbXem[0] = jpegDoc + JPEG_TOI_DA;
  rgbXem[1] = rgbXem[0] + RGB565_BYTE;
}

static void cam_xem_luu(const camera_fb_t *fb) {
  if (!khoaXem || fb->width != 2 * CAM_XEM_RONG || fb->height != 2 * CAM_XEM_CAO ||
      fb->len > JPEG_TOI_DA || xSemaphoreTake(khoaXem, 0) != pdTRUE) return;
  memcpy(jpegMoi, fb->buf, fb->len);
  jpegMoiN = fb->len;
  xSemaphoreGive(khoaXem);
}

const uint8_t *cam_xem_doc() {
  if (!khoaXem || xSemaphoreTake(khoaXem, 0) != pdTRUE) return nullptr;
  const size_t n = jpegMoiN;
  if (n) memcpy(jpegDoc, jpegMoi, n);
  jpegMoiN = 0;
  xSemaphoreGive(khoaXem);
  if (!n) return nullptr;

  const unsigned oMoi = 1 - oDangHien;
  esp_jpeg_image_cfg_t cfg = {};
  cfg.indata = jpegDoc;
  cfg.indata_size = n;
  cfg.outbuf = rgbXem[oMoi];
  cfg.outbuf_size = RGB565_BYTE;
  cfg.out_format = JPEG_IMAGE_FORMAT_RGB565;
  cfg.out_scale = JPEG_IMAGE_SCALE_1_2;
  esp_jpeg_image_output_t kq = {};
  if (esp_jpeg_decode(&cfg, &kq) != ESP_OK || kq.width != CAM_XEM_RONG || kq.height != CAM_XEM_CAO) return nullptr;
  oDangHien = oMoi;
  return rgbXem[oDangHien];
}

bool cam_bat() {
  if (bat) return true;
  if (khoaXem && xSemaphoreTake(khoaXem, portMAX_DELAY) == pdTRUE) {
    jpegMoiN = 0;
    xSemaphoreGive(khoaXem);
  }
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
  cam_xem_luu(fb);
  int ma = gui(fb->buf, fb->len);
  esp_camera_fb_return(fb);
  return ma;
}

const char *cam_ten_cam_bien() {
  if (!bat && !pid) return "-";
  return pid == OV2640_PID ? "OV2640" : pid == OV5640_PID ? "OV5640" : "khac";
}

#else  // CAMERA_BAT 0: moi ham khong lam gi
void cam_xem_khoi_tao() {}
const uint8_t *cam_xem_doc() { return nullptr; }
bool cam_bat() { return false; }
void cam_tat() {}
bool cam_dang_bat() { return false; }
int cam_chup_va(int (*)(const uint8_t *, size_t)) { return -100; }
const char *cam_ten_cam_bien() { return "-"; }
#endif
