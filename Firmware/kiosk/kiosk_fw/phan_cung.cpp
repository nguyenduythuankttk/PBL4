#include "phan_cung.h"
#include <SPI.h>
#include <XPT2046_Touchscreen.h>
#include <esp_heap_caps.h>
#include "cau_hinh.h"

static XPT2046_Touchscreen ts(T_CS);
static volatile uint32_t soKhung = 0;
static uint32_t usDayRaMan = 0;  // GFX: thoi gian day ra man; DMA: thoi gian CHO DMA xong (do khung/giay)

#if VE_DMA
// ===== Man qua esp_lcd + DMA (SPI2 = FSPI), cam ung o HSPI rieng =====
#include <driver/spi_master.h>
#include <esp_lcd_io_spi.h>
#include <esp_lcd_panel_io.h>
#include <esp_lcd_panel_ops.h>
#include <esp_lcd_panel_st7789.h>
static esp_lcd_panel_handle_t panel;
static SPIClass spiCamUng(HSPI);

static bool dma_xong(esp_lcd_panel_io_handle_t, esp_lcd_panel_io_event_data_t *, void *ctx) {
  lv_display_flush_ready((lv_display_t *)ctx);  // bao LVGL: bo dem nay dung lai duoc
  return false;
}

static void flush_cb(lv_display_t *disp, const lv_area_t *a, uint8_t *px) {
  // LVGL ve RGB565 little-endian; ST7789 can big-endian -> dao byte ngay trong bo dem roi giao cho DMA (khong cho)
  lv_draw_sw_rgb565_swap(px, lv_area_get_size(a));
  esp_lcd_panel_draw_bitmap(panel, a->x1, a->y1, a->x2 + 1, a->y2 + 1, px);
  if (lv_display_flush_is_last(disp)) soKhung++;
}

static void man_khoi_tao(lv_display_t *disp) {
  spi_bus_config_t bc = {};
  bc.mosi_io_num = TFT_MOSI;
  bc.miso_io_num = -1;
  bc.sclk_io_num = TFT_SCK;
  bc.quadwp_io_num = -1;
  bc.quadhd_io_num = -1;
  bc.max_transfer_sz = MAN_RONG * DONG_DEM * 2;
  ESP_ERROR_CHECK(spi_bus_initialize(SPI2_HOST, &bc, SPI_DMA_CH_AUTO));
  esp_lcd_panel_io_handle_t io;
  esp_lcd_panel_io_spi_config_t ic = {};
  ic.cs_gpio_num = TFT_CS;
  ic.dc_gpio_num = TFT_DC;
  ic.spi_mode = 0;
  ic.pclk_hz = TFT_SPI_HZ;
  ic.trans_queue_depth = 10;
  ic.on_color_trans_done = dma_xong;
  ic.user_ctx = disp;
  ic.lcd_cmd_bits = 8;
  ic.lcd_param_bits = 8;
  ESP_ERROR_CHECK(esp_lcd_new_panel_io_spi((esp_lcd_spi_bus_handle_t)SPI2_HOST, &ic, &io));
  esp_lcd_panel_dev_config_t pc = {};
  pc.reset_gpio_num = -1;  // RESET man noi vao EN
  pc.rgb_ele_order = LCD_RGB_ELEMENT_ORDER_RGB;
  pc.bits_per_pixel = 16;
  ESP_ERROR_CHECK(esp_lcd_new_panel_st7789(io, &pc, &panel));
  esp_lcd_panel_reset(panel);
  esp_lcd_panel_init(panel);
  esp_lcd_panel_invert_color(panel, false);  // T2: IPS = false
  // Xoay ngang giong GFX rotation 1 (MADCTL MV | MX)
  esp_lcd_panel_swap_xy(panel, true);
  esp_lcd_panel_mirror(panel, true, false);
  esp_lcd_panel_disp_on_off(panel, true);
}

#else
// ===== Man qua Arduino_GFX (cho tung lan ve) =====
#include <Arduino_GFX_Library.h>
#if CAM_UNG_BUS == BUS_CHUNG
// Man va cam ung dung CHUNG doi tuong SPI (giong T3b): moi lan ve / doc deu qua beginTransaction rieng.
static Arduino_DataBus *bus = new Arduino_HWSPI(TFT_DC, TFT_CS, TFT_SCK, TFT_MOSI, T_MISO, &SPI, true);
#else
// Giu is_shared_interface = true: voi false, GFX bo qua beginTransaction va SPI man chay ~1 MHz (do 17/11).
static Arduino_DataBus *bus = new Arduino_HWSPI(TFT_DC, TFT_CS, TFT_SCK, TFT_MOSI, GFX_NOT_DEFINED, &SPI, true);
static SPIClass spiCamUng(HSPI);
#endif
static Arduino_GFX *gfx = new Arduino_ST7789(bus, GFX_NOT_DEFINED, 1 /* ngang 320x240 */, false /* IPS: T2 */, 240, 320);

static void flush_cb(lv_display_t *disp, const lv_area_t *a, uint8_t *px) {
  uint32_t t = micros();
  // draw16bitRGBBitmap nhan RGB565 theo thu tu byte cua CPU (little-endian) va tu dao byte khi day ra SPI
  gfx->draw16bitRGBBitmap(a->x1, a->y1, (uint16_t *)px, lv_area_get_width(a), lv_area_get_height(a));
  usDayRaMan += micros() - t;
  if (lv_display_flush_is_last(disp)) soKhung++;
  lv_display_flush_ready(disp);
}

static void man_khoi_tao(lv_display_t *) {
  if (!gfx->begin(TFT_SPI_HZ)) Serial.println("gfx->begin() LOI: kiem day CS/DC/SCK/SDI");
  gfx->fillScreen(0xF77C);  // mau giay #F3EEE0 -> khong nhay trang luc LVGL chua ve
}
#endif

uint32_t pc_us_day_ra_man() { return usDayRaMan; }

static void doc_cam_ung(lv_indev_t *, lv_indev_data_t *d) {
  if (ts.touched()) {  // thu vien da loc luc an >= 300
    TS_Point p = ts.getPoint();
    if (p.z >= CAM_Z_MIN) {
      int32_t x = (int32_t)(p.x - CAM_X0) * (MAN_RONG - 1) / (CAM_X1 - CAM_X0);
      int32_t y = (int32_t)(p.y - CAM_Y0) * (MAN_CAO - 1) / (CAM_Y1 - CAM_Y0);
      d->point.x = constrain(x, 0, MAN_RONG - 1);
      d->point.y = constrain(y, 0, MAN_CAO - 1);
      d->state = LV_INDEV_STATE_PRESSED;
      return;
    }
  }
  d->state = LV_INDEV_STATE_RELEASED;
}

static uint32_t tick_ms() { return millis(); }

void pc_khoi_tao() {
  lv_init();
  lv_tick_set_cb(tick_ms);
  lv_display_t *disp = lv_display_create(MAN_RONG, MAN_CAO);
  man_khoi_tao(disp);
  Serial.printf("Man: %s, SPI %d MHz\n", VE_DMA ? "esp_lcd + DMA" : "Arduino_GFX", TFT_SPI_HZ / 1000000);
#if CAM_UNG_BUS == BUS_CHUNG
  ts.begin(SPI);  // dung lai SPI da khoi tao boi man (chan 21/42/47)
  Serial.println("Cam ung: BUS_CHUNG (SCK 21, MOSI 47, MISO 42, CS 39, chung SPI voi man)");
#else
  spiCamUng.begin(T_SCK, T_MISO, T_MOSI, T_CS);
  ts.begin(spiCamUng);
  Serial.printf("Cam ung: BUS_RIENG (SCK %d, MOSI %d, MISO %d, CS %d, HSPI rieng)\n", T_SCK, T_MOSI, T_MISO, T_CS);
#endif
  ts.setRotation(1);

  const size_t sz = MAN_RONG * DONG_DEM * 2;
  void *b1 = heap_caps_malloc(sz, MALLOC_CAP_DMA | MALLOC_CAP_INTERNAL);
  void *b2 = heap_caps_malloc(sz, MALLOC_CAP_DMA | MALLOC_CAP_INTERNAL);
  if (!b1 || !b2) Serial.println("LOI: khong cap duoc bo dem ve trong RAM trong");
  lv_display_set_buffers(disp, b1, b2, sz, LV_DISPLAY_RENDER_MODE_PARTIAL);
  lv_display_set_flush_cb(disp, flush_cb);

  lv_indev_t *in = lv_indev_create();
  lv_indev_set_type(in, LV_INDEV_TYPE_POINTER);
  lv_indev_set_read_cb(in, doc_cam_ung);
}

uint32_t pc_so_khung() { return soKhung; }

static uint32_t crc32(const uint8_t *d, size_t n) {
  uint32_t c = 0xFFFFFFFF;
  for (size_t i = 0; i < n; i++) {
    c ^= d[i];
    for (int k = 0; k < 8; k++) c = (c >> 1) ^ (0xEDB88320 & (0 - (c & 1)));
  }
  return ~c;
}

static volatile bool dangChup = false;
bool pc_dang_chup() { return dangChup; }

// Giao thuc: "\nSNAP <ten> <w> <h> <stride> <so_byte> <crc32 hex>\n" + du lieu RGB565 (little-endian) + "\nENDSNAP\n"
void pc_chup_man(const char *ten) {
  lv_draw_buf_t *b = lv_snapshot_take(lv_screen_active(), LV_COLOR_FORMAT_RGB565);
  if (!b) {
    Serial.println("SNAPLOI khong du bo nho");
    return;
  }
  dangChup = true;
  delay(5);  // cho task mang in xong dong dang in (neu co)
#if ARDUINO_USB_CDC_ON_BOOT
  Serial.setTxTimeoutMs(2000);  // anh 150 KB: phai cho may tinh doc kip, khong duoc bo byte nao
#endif
  const uint32_t w = b->header.w, h = b->header.h, stride = b->header.stride;
  const size_t n = (size_t)stride * h;
  Serial.printf("\nSNAP %s %u %u %u %u %08lx\n", ten, (unsigned)w, (unsigned)h, (unsigned)stride, (unsigned)n,
                (unsigned long)crc32(b->data, n));
  const uint8_t *p = b->data;
  size_t con = n;
  while (con) {
    size_t k = con > 4096 ? 4096 : con;
    Serial.write(p, k);
    p += k;
    con -= k;
  }
  Serial.flush();
  Serial.println("\nENDSNAP");
#if ARDUINO_USB_CDC_ON_BOOT
  Serial.setTxTimeoutMs(0);
#endif
  dangChup = false;
  lv_draw_buf_destroy(b);
}

void pc_in_bo_nho() {
  Serial.printf("BO NHO: RAM trong con %u KB (khoi lon nhat %u KB) / PSRAM con %u KB tren %u KB\n",
                (unsigned)(heap_caps_get_free_size(MALLOC_CAP_INTERNAL) / 1024),
                (unsigned)(heap_caps_get_largest_free_block(MALLOC_CAP_INTERNAL) / 1024),
                (unsigned)(ESP.getFreePsram() / 1024), (unsigned)(ESP.getPsramSize() / 1024));
}
