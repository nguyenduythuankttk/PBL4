// Doc JSON nho (vai KB, vd. phan hoi /devices/me/latest) KHONG can thu vien ngoai.
// Biet chuoi va ky tu thoat (\" \\ \uXXXX), nen chu "status" nam trong ten mon khong bi nham la khoa.
// Chi doc, khong cap phat bo nho. Thu tren PC: cong-cu/thu_json.cpp (g++).
#pragma once
#include <stdint.h>
#include <stdlib.h>
#include <string.h>

namespace jsn {

inline const char *bo_trang(const char *p, const char *e) {
  while (p < e && (*p == ' ' || *p == '\n' || *p == '\r' || *p == '\t')) p++;
  return p;
}

// p tro vao dau " mo; tra ve vi tri ngay sau dau " dong
inline const char *qua_chuoi(const char *p, const char *e) {
  for (p++; p < e; p++) {
    if (*p == '\\') p++;
    else if (*p == '"') return p + 1;
  }
  return e;
}

// nhay qua 1 gia tri bat ky (chuoi, so, true/false/null, object, mang)
inline const char *qua_gia_tri(const char *p, const char *e) {
  p = bo_trang(p, e);
  if (p >= e) return e;
  if (*p == '"') return qua_chuoi(p, e);
  if (*p == '{' || *p == '[') {
    int sau = 0;
    while (p < e) {
      if (*p == '"') {
        p = qua_chuoi(p, e);
        continue;
      }
      if (*p == '{' || *p == '[') sau++;
      else if ((*p == '}' || *p == ']') && --sau == 0) return p + 1;
      p++;
    }
    return e;
  }
  while (p < e && *p != ',' && *p != '}' && *p != ']') p++;
  return p;
}

// Trong object bat dau o v ('{'), tim khoa o CAP NGAY DUOI (khong vao object con).
// Tra ve con tro vao gia tri cua khoa, hoac nullptr neu khong co / v khong phai object.
inline const char *tim(const char *v, const char *e, const char *khoa) {
  if (!v) return nullptr;
  const char *p = bo_trang(v, e);
  if (p >= e || *p != '{') return nullptr;
  const size_t n = strlen(khoa);
  p++;
  while (p < e) {
    p = bo_trang(p, e);
    if (p >= e || *p == '}') return nullptr;
    if (*p == ',') {
      p++;
      continue;
    }
    if (*p != '"') return nullptr;
    const char *k0 = p + 1, *k1 = qua_chuoi(p, e);  // k1: sau dau " dong
    p = bo_trang(k1, e);
    if (p >= e || *p != ':') return nullptr;
    p = bo_trang(p + 1, e);
    if ((size_t)(k1 - 1 - k0) == n && memcmp(k0, khoa, n) == 0) return p;
    p = qua_gia_tri(p, e);
  }
  return nullptr;
}

// Duyet mang: phan tu dau tien (i = nullptr) hoac phan tu sau i. Het mang -> nullptr.
inline const char *phan_tu(const char *mang, const char *i, const char *e) {
  if (!mang) return nullptr;
  const char *p;
  if (!i) {
    p = bo_trang(mang, e);
    if (p >= e || *p != '[') return nullptr;
    p = bo_trang(p + 1, e);
  } else {
    p = bo_trang(qua_gia_tri(i, e), e);
    if (p >= e || *p != ',') return nullptr;
    p = bo_trang(p + 1, e);
  }
  return (p >= e || *p == ']') ? nullptr : p;
}

inline uint32_t hex4(const char *p) {
  uint32_t u = 0;
  for (int i = 0; i < 4; i++) {
    char c = p[i];
    u = (u << 4) | (uint32_t)(c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'f' ? c - 'a' + 10 : c >= 'A' && c <= 'F' ? c - 'A' + 10 : 0);
  }
  return u;
}

inline bool la_null(const char *v) { return !v || strncmp(v, "null", 4) == 0; }
inline bool dung(const char *v) { return v && strncmp(v, "true", 4) == 0; }
// So: strtod dung lai o ky tu khong phai so (bo dem phai ket thuc bang '\0' o dau do phia sau)
inline double so(const char *v, double macDinh = 0) {
  if (!v || la_null(v)) return macDinh;
  char *het;
  double d = strtod(v, &het);
  return het == v ? macDinh : d;
}

// Doc chuoi o v vao out (UTF-8, ket thuc '\0', cat neu dai qua n-1 byte, khong cat giua 1 chu nhieu byte).
// Giai ma \" \\ \/ \b \f \n \r \t \uXXXX (ca cap thay the UTF-16). Tra ve false neu v khong phai chuoi.
inline bool chuoi(const char *v, const char *e, char *out, size_t n) {
  if (!n) return false;
  out[0] = 0;
  if (!v || v >= e || *v != '"') return false;
  size_t k = 0;
  bool day = false;
  auto ghi = [&](const char *b, size_t m) {
    if (day || k + m >= n) {  // het cho: dung ghi, khong cat giua 1 chu nhieu byte
      day = true;
      return;
    }
    memcpy(out + k, b, m);
    k += m;
  };
  for (const char *p = v + 1; p < e && *p != '"'; p++) {
    if (*p != '\\') {
      size_t m = 1;  // chep nguyen 1 chu UTF-8 (1-4 byte) de khong cat giua chu
      const unsigned char c0 = (unsigned char)*p;
      if (c0 >= 0xF0) m = 4;
      else if (c0 >= 0xE0) m = 3;
      else if (c0 >= 0xC0) m = 2;
      if (p + m > e) m = (size_t)(e - p);
      ghi(p, m);
      p += m - 1;
      continue;
    }
    if (++p >= e) break;
    char c = *p;
    if (c == 'u' && p + 4 < e) {
      uint32_t u = (uint32_t)hex4(p + 1);
      p += 4;
      if (u >= 0xD800 && u <= 0xDBFF && p + 6 < e && p[1] == '\\' && p[2] == 'u') {
        uint32_t lo = (uint32_t)hex4(p + 3);
        if (lo >= 0xDC00 && lo <= 0xDFFF) {
          u = 0x10000 + ((u - 0xD800) << 10) + (lo - 0xDC00);
          p += 6;
        }
      }
      char b[4];
      size_t m;
      if (u < 0x80) { b[0] = (char)u; m = 1; }
      else if (u < 0x800) { b[0] = (char)(0xC0 | (u >> 6)); b[1] = (char)(0x80 | (u & 0x3F)); m = 2; }
      else if (u < 0x10000) { b[0] = (char)(0xE0 | (u >> 12)); b[1] = (char)(0x80 | ((u >> 6) & 0x3F)); b[2] = (char)(0x80 | (u & 0x3F)); m = 3; }
      else { b[0] = (char)(0xF0 | (u >> 18)); b[1] = (char)(0x80 | ((u >> 12) & 0x3F)); b[2] = (char)(0x80 | ((u >> 6) & 0x3F)); b[3] = (char)(0x80 | (u & 0x3F)); m = 4; }
      ghi(b, m);
      continue;
    }
    char t = c == 'n' ? '\n' : c == 't' ? '\t' : c == 'r' ? '\r' : c == 'b' ? '\b' : c == 'f' ? '\f' : c;
    ghi(&t, 1);
  }
  out[k] = 0;
  return true;
}

}  // namespace jsn
