// Bang food_id -> label. CHI task mang dung (bm_doc_luu, bm_tai_tu_server, bm_label) -> khong can khoa.
// Luu LittleFS /bang_mon.txt, moi dong "food_id label". Khoi dong mat mang -> dung bang da luu.
#include "bang_mon.h"
#include <Arduino.h>
#include <LittleFS.h>
#include "doc_mon.h"
#include "ket_noi.h"
#include "may_chu.h"

#define MON_TOI_DA 64
#define FILE_BANG "/bang_mon.txt"

struct Dong {
  int id;
  char label[32];
};
static Dong bang[MON_TOI_DA], tam[MON_TOI_DA];
static int soBang = 0, soTam = 0;

int bm_so_mon() { return soBang; }

const char *bm_label(int foodId) {
  for (int i = 0; i < soBang; i++)
    if (bang[i].id == foodId) return bang[i].label;
  return nullptr;
}

void bm_doc_luu() {
  File f = LittleFS.open(FILE_BANG, "r");
  if (!f) {
    kn_log("BANG MON: chua co bang da luu (%s)", FILE_BANG);
    return;
  }
  soBang = 0;
  while (f.available() && soBang < MON_TOI_DA) {
    String d = f.readStringUntil('\n');
    int sp = d.indexOf(' ');
    if (sp <= 0) continue;
    bang[soBang].id = d.substring(0, sp).toInt();
    strlcpy(bang[soBang].label, d.substring(sp + 1).c_str(), sizeof(bang[0].label));
    if (bang[soBang].id > 0 && bang[soBang].label[0]) soBang++;
  }
  f.close();
  kn_log("BANG MON: doc %d mon tu LittleFS", soBang);
}

// Nhan tung byte phan hoi (HTTPClient da bo "chunked") va dua cho DocMon -> khong giu ca phan hoi trong RAM
class LuongMon : public Stream {
 public:
  DocMon d;
  size_t write(uint8_t c) override {
    d.an((char)c);
    return 1;
  }
  size_t write(const uint8_t *b, size_t n) override {
    for (size_t i = 0; i < n; i++) d.an((char)b[i]);
    return n;
  }
  int available() override { return 0; }
  int read() override { return -1; }
  int peek() override { return -1; }
  void flush() override {}
};

static void luu_tam(int id, const char *label, void *) {
  if (soTam >= MON_TOI_DA) return;
  tam[soTam].id = id;
  strlcpy(tam[soTam].label, label, sizeof(tam[0].label));
  soTam++;
}

bool bm_tai_tu_server() {
  soTam = 0;
  long total = -1;
  for (int trang = 1; trang <= 10; trang++) {  // size toi da 30 (dto.go ListQuery) -> lap trang theo total
    LuongMon l;
    l.d.luu = luu_tam;
    char duong[48];
    snprintf(duong, sizeof(duong), "/api/v1/foods?page=%d&size=30", trang);
    int ma = mc_get_luong(duong, &l);
    if (ma != 200) {
      kn_log("BANG MON: GET %s -> %d, giu bang cu (%d mon)", duong, ma, soBang);
      return false;
    }
    total = l.d.total;
    if (l.d.soMon == 0 || (total >= 0 && soTam >= total)) break;
  }
  if (soTam == 0) {
    kn_log("BANG MON: server tra 0 mon, giu bang cu (%d mon)", soBang);
    return false;
  }
  if (total > MON_TOI_DA) kn_log("BANG MON: server co %ld mon, chi giu %d", total, MON_TOI_DA);
  memcpy(bang, tam, sizeof(Dong) * soTam);
  soBang = soTam;
  File f = LittleFS.open(FILE_BANG, "w");
  if (f) {
    for (int i = 0; i < soBang; i++) f.printf("%d %s\n", bang[i].id, bang[i].label);
    f.close();
  } else {
    kn_log("BANG MON: khong ghi duoc %s", FILE_BANG);
  }
  kn_log("BANG MON: tai %d mon tu server (total %ld), da luu LittleFS", soBang, total);
  return true;
}
