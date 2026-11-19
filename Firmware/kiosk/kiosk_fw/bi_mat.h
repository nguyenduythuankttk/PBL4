// Lay WiFi + dia chi server + device key. Chi ket_noi.cpp va may_chu.cpp include file nay.
// secrets.h (nguoi dung tu tao, khong commit) uu tien; chua co thi dung gia tri GIA trong secrets.example.h.
#pragma once
#include "json_nho.h"
#if __has_include("secrets.h")
#include "secrets.h"
#define CO_SECRETS 1
#else
#include "secrets.example.h"
#define CO_SECRETS 0
#endif
