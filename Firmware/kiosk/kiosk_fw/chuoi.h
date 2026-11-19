// Bang chuoi man kiosk SAN - 3 ngon ngu. File UTF-8.
// TAM THOI: khi PR i18n-nguon-chung merge, file nay se sinh tu i18n/ui.tsv (dich kiosk) bang scripts/i18n_build.py.
// Ban EN va JA do Claude Code soan 17/11/2026, CHUA DUYET (can nguoi biet tieng duyet).
// Quy tac: dong to <= 18 ky tu, dong nho <= 32 (JA: 1 chu = 2). "\n" = xuong dong co chu dich.
// (Ten file la chuoi.h, KHONG dat strings.h: trung header chuan <strings.h> cua thu vien C.)
// cong-cu/tao_font.py doc file nay de lay danh sach chu Nhat can nhung vao font: them chu moi -> chay lai tao_font.py.
#pragma once

enum NgonNgu { NN_VI = 0, NN_EN = 1, NN_JA = 2, NN_SO = 3 };

enum ChuoiId {
  S_QUET_MON,      // nut lon man Cho
  S_DAT_MON,       // tieu de man Dang quet
  S_HUY,           // nut Huy man Dang quet
  S_QUET_TIEP,     // nut man Ket qua
  S_CHUA_NHAN_RA,  // tieu de man Chua ro
  S_GOI_Y_CHUA_RO, // dong phu man Chua ro
  S_THU_LAI,       // nut man Chua ro
  S_MAT_KET_NOI,   // tieu de man Mat ket noi
  S_DANG_THU_LAI,  // dong phu man Mat ket noi
  S_SO
};

static const char *const CHUOI[S_SO][NN_SO] = {
  // 19/11: lay tu A. PBL4\i18n-noi-dung\ui-dong-doi.tsv (D1, Claude chat). EN da duyet; JA CHO NGUOI DUNG DUYET.
  /* S_QUET_MON      */ {"QUÉT\nMÓN", "SCAN", "スキャン"},                          // kiosk_scan_button
  /* S_DAT_MON       */ {"Đặt món vào giữa khay", "Place the dish on the tray", "料理を中央に置いてください"},  // kiosk_place_dish
  /* S_HUY           */ {"Hủy", "Cancel", "キャンセル"},                            // kiosk_cancel
  /* S_QUET_TIEP     */ {"Quét tiếp", "Scan next", "次の料理へ"},                   // kiosk_scan_next
  /* S_CHUA_NHAN_RA  */ {"Chưa nhận\nra món", "Dish not\nrecognized", "料理が\nわかりません"},  // kiosk_unknown_title
  /* S_GOI_Y_CHUA_RO */ {"Đặt món giữa khay,\nđủ sáng", "Center the dish,\nadd more light", "料理を中央に置き\n明るくしてください"},  // kiosk_unknown_body
  /* S_THU_LAI       */ {"Thử lại", "Try again", "もう一度"},                       // kiosk_rescan
  /* S_MAT_KET_NOI   */ {"Mất kết nối\nmáy chủ", "Can't reach\nthe server", "サーバーに\n接続できません"},  // kiosk_offline
  /* S_DANG_THU_LAI  */ {"Đang thử lại…", "Retrying…", "再接続中…"},               // kiosk_retrying
};

// Chip chon ngon ngu: viet bang ten goc cua tung tieng, khong dich.
static const char *const TEN_NGON_NGU[NN_SO] = {"VI", "EN", "日本語"};

// Ten 30 mon: mon.h (sinh tu i18n/foods.tsv bang cong-cu/tao_bang_mon.py). Ban 17/11 co bang MON_GIA 3 mon o day:
// 3 ten EN/JA tam cua bang do duoc giu trong mon.h (danh dau "tam, cho D1").
