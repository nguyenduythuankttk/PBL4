#include "sticker.h"
#include <Arduino.h>
#include <LittleFS.h>
#include <esp_heap_caps.h>
#include "images.h"

static bool fsOk = false;
static int soFile = 0;

// 2 o luan phien: o vua nap la sticker dang hien; o kia (cu) duoc dung lai cho mon tiep theo.
struct O {
  lv_image_dsc_t dsc;
  uint8_t *buf;
  size_t cap;
  char ma[32];
};
static O o[2];
static int moiNhat = 1;

void st_khoi_tao() {
  // Vung "spiffs" trong partitions.csv. Gan khong duoc (chua nap anh LittleFS / vung hong) -> dinh dang lai vung
  // NAY (chi vung LittleFS cua kiosk) de bang mon van luu duoc; sticker se thieu toi khi nap tao_littlefs.py.
  fsOk = LittleFS.begin(true, "/littlefs", 10, "spiffs");
  if (!fsOk) {
    Serial.println("STICKER: khong gan duoc LittleFS");
    return;
  }
  File d = LittleFS.open("/mon");
  if (d && d.isDirectory())
    for (File f = d.openNextFile(); f; f = d.openNextFile()) soFile++;
  Serial.printf("STICKER: LittleFS %u/%u KB, %d sticker trong /mon\n", (unsigned)(LittleFS.usedBytes() / 1024),
                (unsigned)(LittleFS.totalBytes() / 1024), soFile);
}

int st_so_file() { return soFile; }

// Du phong: 3 sticker nhung san trong ma (ban giao dien da duyet) khi LittleFS chua co file
static const lv_image_dsc_t *nhung_san(const char *ma) {
  if (!strcmp(ma, "bun_bo_hue")) return &img_mon_bun_bo_hue;
  if (!strcmp(ma, "pho")) return &img_mon_pho;
  if (!strcmp(ma, "banh_mi")) return &img_mon_banh_mi;
  return nullptr;
}

const lv_image_dsc_t *st_lay(const char *ma) {
  if (!ma || !ma[0]) return nullptr;
  for (int i = 0; i < 2; i++)
    if (o[i].buf && !strcmp(o[i].ma, ma)) return &o[i].dsc;
  char p[48];
  snprintf(p, sizeof(p), "/mon/%s.bin", ma);
  File f = fsOk ? LittleFS.open(p, "r") : File();
  if (!f) {
    const lv_image_dsc_t *d = nhung_san(ma);
    Serial.printf("STICKER: %s khong co trong LittleFS%s\n", p, d ? " -> dung ban nhung san" : " -> de trong (khong ve thay)");
    return d;
  }
  const size_t n = f.size();
  lv_image_header_t hd;
  if (n <= sizeof(hd) || f.read((uint8_t *)&hd, sizeof(hd)) != sizeof(hd) || hd.magic != LV_IMAGE_HEADER_MAGIC ||
      hd.cf != LV_COLOR_FORMAT_RGB565A8 || (size_t)hd.w * hd.h * 3 != n - sizeof(hd)) {
    Serial.printf("STICKER: %s sai dinh dang (%u byte)\n", p, (unsigned)n);
    f.close();
    return nhung_san(ma);
  }
  const int k = 1 - moiNhat;  // o cu, khong dang hien
  O &x = o[k];
  if (x.buf) lv_image_cache_drop(&x.dsc);
  const size_t can = n - sizeof(hd);
  if (x.cap < can) {
    heap_caps_free(x.buf);
    x.buf = (uint8_t *)heap_caps_malloc(can, MALLOC_CAP_SPIRAM);
    x.cap = x.buf ? can : 0;
  }
  if (!x.buf || f.read(x.buf, can) != can) {
    Serial.printf("STICKER: khong doc duoc %s vao PSRAM\n", p);
    f.close();
    x.ma[0] = 0;
    return nhung_san(ma);
  }
  f.close();
  x.dsc.header = hd;
  x.dsc.data_size = can;
  x.dsc.data = x.buf;
  strlcpy(x.ma, ma, sizeof(x.ma));
  moiNhat = k;
  return &x.dsc;
}
