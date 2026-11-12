#include <Arduino.h>
#include "esp_camera.h"
#include <WiFi.h>
#include <HTTPClient.h>

// ===========================
// Select camera model in board_config.h
// ===========================
#include "board_config.h"

// ===========================
// WiFi, serverUrl, deviceKey nằm trong secrets.h (không commit, xem .gitignore).
// Lần đầu: chép secrets.example.h thành secrets.h rồi điền. Device key lấy ở web admin > Thiết bị ESP
// (Thêm thiết bị, hoặc "Tạo lại khoá" khi key bị lộ: key cũ hết hiệu lực ngay).
// ===========================
#include "secrets.h"

void startCameraServer();
void setupLedFlash();

// Luồng chính: ESP chỉ phát video liên tục ở http://<IP>:81/stream. demo_web.py (AI) đọc luồng này,
// chốt món khi 6 khung liên tiếp cùng 1 món, rồi gửi kết quả lên server. ESP không tự chụp/gửi ảnh.
// Báo IP trong mạng LAN lên server (POST /api/v1/devices/heartbeat) để chủ và thành viên (đã quét QR) biết camera đang bật.
// Gửi lúc khởi động, mỗi 60 giây và khi đổi IP.
const unsigned long HEARTBEAT_MS = 60000;
unsigned long lastHeartbeat = 0;
String lastIp;  // IP đã gửi lần gần nhất (gửi lỗi thì 60 giây sau gửi lại)

void sendHeartbeat() {
  lastHeartbeat = millis();
  lastIp = WiFi.localIP().toString();
  if (!*deviceKey) {
    Serial.println("Heartbeat: chua nhap deviceKey trong firmware");
    return;
  }
  HTTPClient http;
  http.begin(String(serverUrl) + "/api/v1/devices/heartbeat");
  http.addHeader("Content-Type", "application/json");
  http.addHeader("X-Device-Key", deviceKey);
  http.setConnectTimeout(3000);
  http.setTimeout(5000);
  int code = http.POST("{\"ip\":\"" + lastIp + "\"}");
  http.end();
  Serial.printf("Heartbeat %s: HTTP %d\n", lastIp.c_str(), code);  // 204 = server đã lưu IP
}

void setup() {
  Serial.begin(115200);
  Serial.setDebugOutput(true);
  Serial.println();

  camera_config_t config;
  config.ledc_channel = LEDC_CHANNEL_0;
  config.ledc_timer = LEDC_TIMER_0;
  config.pin_d0 = Y2_GPIO_NUM;
  config.pin_d1 = Y3_GPIO_NUM;
  config.pin_d2 = Y4_GPIO_NUM;
  config.pin_d3 = Y5_GPIO_NUM;
  config.pin_d4 = Y6_GPIO_NUM;
  config.pin_d5 = Y7_GPIO_NUM;
  config.pin_d6 = Y8_GPIO_NUM;
  config.pin_d7 = Y9_GPIO_NUM;
  config.pin_xclk = XCLK_GPIO_NUM;
  config.pin_pclk = PCLK_GPIO_NUM;
  config.pin_vsync = VSYNC_GPIO_NUM;
  config.pin_href = HREF_GPIO_NUM;
  config.pin_sccb_sda = SIOD_GPIO_NUM;
  config.pin_sccb_scl = SIOC_GPIO_NUM;
  config.pin_pwdn = PWDN_GPIO_NUM;
  config.pin_reset = RESET_GPIO_NUM;
  config.xclk_freq_hz = 20000000;
  config.frame_size = FRAMESIZE_UXGA;
  config.pixel_format = PIXFORMAT_JPEG;  // for streaming
  //config.pixel_format = PIXFORMAT_RGB565; // for face detection/recognition
  config.grab_mode = CAMERA_GRAB_WHEN_EMPTY;
  config.fb_location = CAMERA_FB_IN_PSRAM;
  config.jpeg_quality = 12;
  config.fb_count = 1;

  // if PSRAM IC present, init with UXGA resolution and higher JPEG quality
  //                      for larger pre-allocated frame buffer.
  if (config.pixel_format == PIXFORMAT_JPEG) {
    if (psramFound()) {
      config.jpeg_quality = 10;
      config.fb_count = 2;
      config.grab_mode = CAMERA_GRAB_LATEST;
    } else {
      // Limit the frame size when PSRAM is not available
      config.frame_size = FRAMESIZE_SVGA;
      config.fb_location = CAMERA_FB_IN_DRAM;
    }
  } else {
    // Best option for face detection/recognition
    config.frame_size = FRAMESIZE_240X240;
#if CONFIG_IDF_TARGET_ESP32S3
    config.fb_count = 2;
#endif
  }

#if defined(CAMERA_MODEL_ESP_EYE)
  pinMode(13, INPUT_PULLUP);
  pinMode(14, INPUT_PULLUP);
#endif

  // camera init
  esp_err_t err = esp_camera_init(&config);
  if (err != ESP_OK) {
    Serial.printf("Camera init failed with error 0x%x", err);
    return;
  }

  sensor_t *s = esp_camera_sensor_get();
  // initial sensors are flipped vertically and colors are a bit saturated
  if (s->id.PID == OV3660_PID) {
    s->set_vflip(s, 1);        // flip it back
    s->set_brightness(s, 1);   // up the brightness just a bit
    s->set_saturation(s, -2);  // lower the saturation
  }
  // drop down frame size for higher initial frame rate
  if (config.pixel_format == PIXFORMAT_JPEG) {
    s->set_framesize(s, FRAMESIZE_QVGA);
  }

#if defined(CAMERA_MODEL_M5STACK_WIDE) || defined(CAMERA_MODEL_M5STACK_ESP32CAM)
  s->set_vflip(s, 1);
  s->set_hmirror(s, 1);
#endif

#if defined(CAMERA_MODEL_ESP32S3_EYE)
  s->set_vflip(s, 1);
#endif

// Setup LED FLash if LED pin is defined in camera_pins.h
#if defined(LED_GPIO_NUM)
  setupLedFlash();
#endif

  WiFi.begin(ssid, password);
  WiFi.setSleep(false);

  Serial.print("WiFi connecting");
  while (WiFi.status() != WL_CONNECTED) {
    delay(500);
    Serial.print(".");
  }
  Serial.println("");
  Serial.println("WiFi connected");

  startCameraServer();

  Serial.print("Camera Ready! Use 'http://");
  Serial.print(WiFi.localIP());
  Serial.println("' to connect");
  Serial.printf("AI doc video: python demo_web.py --source http://%s:81/stream\n", WiFi.localIP().toString().c_str());
  sendHeartbeat();
}

void loop() {
  // Web server (video) chạy ở task khác; loop chỉ gửi heartbeat
  if (WiFi.status() == WL_CONNECTED &&
      (millis() - lastHeartbeat >= HEARTBEAT_MS || WiFi.localIP().toString() != lastIp)) {
    sendHeartbeat();
  }
  delay(50);
}
