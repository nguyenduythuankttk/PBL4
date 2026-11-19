// Doc LUONG phan hoi GET /api/v1/foods tung ky tu, CHI giu food_id + label (bo qua mo ta, anh, tu khoa...).
// Khong can giu ca phan hoi trong RAM (moi trang 30 mon co the vai chuc KB). C++ thuan: thu tren PC (cong-cu/thu_json.cpp).
// Dang: {"items":[{"food_id":1,"name":"..","label":"banh_beo","search_key":[..],"description":"..","images":[..],
//        "sizes":[..]},...],"total":30,"page":1,"size":30}       (Server/internal/food/dto.go ListResponse)
#pragma once
#include <stdlib.h>
#include <string.h>

struct DocMon {
  typedef void (*HamLuu)(int foodId, const char *label, void *ud);
  HamLuu luu = nullptr;
  void *ud = nullptr;
  long total = -1;  // "total" o cap ngoai cung (-1 = chua thay)
  int soMon = 0;    // so cap (food_id, label) da luu trong lan doc nay

  void an(char c) {
    if (trongChuoi) {
      if (thoat) thoat = false;
      else if (c == '\\') { thoat = true; return; }
      else if (c == '"') { het_chuoi(); return; }
      if (nBuf < (int)sizeof(buf) - 1) buf[nBuf++] = c;
      return;
    }
    if (dangSo && !((c >= '0' && c <= '9') || c == '.' || c == '-' || c == '+' || c == 'e' || c == 'E')) het_so();
    switch (c) {
      case '"': trongChuoi = true; nBuf = 0; break;
      case ':': if (coKhoa) { strcpy(khoa, buf2); choGiaTri = true; } coKhoa = false; break;
      case '{':
      case '[':
        sau++;
        choGiaTri = false;
        if (c == '{' && sau == 3) { id = -1; label[0] = 0; }
        break;
      case '}':
      case ']':
        if (c == '}' && sau == 3 && id > 0 && label[0]) {
          if (luu) luu(id, label, ud);
          soMon++;
        }
        sau--;
        choGiaTri = false;
        break;
      case ',': choGiaTri = false; coKhoa = false; break;
      default:
        if (choGiaTri && !dangSo && ((c >= '0' && c <= '9') || c == '-')) { dangSo = true; nSo = 0; }
        if (dangSo && nSo < (int)sizeof(so) - 1) so[nSo++] = c;
    }
  }

 private:
  int sau = 0;
  bool trongChuoi = false, thoat = false, choGiaTri = false, coKhoa = false, dangSo = false;
  char buf[48];
  int nBuf = 0;
  char buf2[24];     // chuoi vua doc xong (ung vien ten khoa)
  char khoa[24] = "";
  char so[24];
  int nSo = 0;
  int id = -1;
  char label[40];

  void het_chuoi() {
    trongChuoi = false;
    buf[nBuf] = 0;
    if (choGiaTri) {  // chuoi la GIA TRI cua khoa
      if (sau == 3 && !strcmp(khoa, "label")) strncpy(label, buf, sizeof(label) - 1), label[sizeof(label) - 1] = 0;
      choGiaTri = false;
    } else {  // chuoi la TEN KHOA (neu sau no la dau :)
      strncpy(buf2, buf, sizeof(buf2) - 1);
      buf2[sizeof(buf2) - 1] = 0;
      coKhoa = true;
    }
  }
  void het_so() {
    dangSo = false;
    so[nSo] = 0;
    if (choGiaTri) {
      if (sau == 3 && !strcmp(khoa, "food_id")) id = atoi(so);
      else if (sau == 1 && !strcmp(khoa, "total")) total = atol(so);
    }
    choGiaTri = false;
  }
};
