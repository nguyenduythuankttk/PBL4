// FILE SINH TỰ ĐỘNG — sửa i18n/*.tsv rồi chạy: python3 scripts/i18n_build.py
// Ten 30 mon VI / EN / JA tu i18n/foods.tsv. "" = chua co ban dich -> giao dien hien ten VI.
#pragma once

struct Mon {
  const char *ma;  // label AI = ten file sticker /mon/<ma>.bin
  const char *ten[3];
};

static const Mon MON[] = {
    {"banh_beo", {"Bánh bèo", "Mini steamed rice cakes", "バインベオ"}},
    {"banh_bot_loc", {"Bánh bột lọc", "Tapioca shrimp dumplings", "バインボットロック"}},
    {"banh_can", {"Bánh căn", "Mini rice pancakes", "バインカン"}},
    {"banh_canh", {"Bánh canh", "Thick noodle soup", "バインカイン"}},
    {"banh_chung", {"Bánh chưng", "Square sticky rice cake", "バインチュン"}},
    {"banh_cuon", {"Bánh cuốn", "Steamed rice rolls", "バインクオン"}},
    {"banh_duc", {"Bánh đúc", "Soft rice flour cake", "バインドゥック"}},
    {"banh_gio", {"Bánh giò", "Pyramid rice dumpling", "バインゾー"}},
    {"banh_khot", {"Bánh khọt", "Crispy mini pancakes", "バインコット"}},
    {"banh_mi", {"Bánh mì", "Vietnamese sandwich", "バインミー"}},
    {"banh_pia", {"Bánh pía", "Flaky durian pastry", "バインピア"}},
    {"banh_tet", {"Bánh tét", "Sticky rice log cake", "バインテット"}},
    {"banh_trang_nuong", {"Bánh tráng nướng", "Grilled rice paper", "バインチャンヌオン"}},
    {"banh_xeo", {"Bánh xèo", "Crispy sizzling pancake", "バインセオ"}},
    {"bun_bo_hue", {"Bún bò Huế", "Hue beef noodle soup", "ブンボーフエ"}},
    {"bun_dau_mam_tom", {"Bún đậu mắm tôm", "Noodles with fried tofu", "ブンダウマムトム"}},
    {"bun_mam", {"Bún mắm", "Fermented fish noodle soup", "ブンマム"}},
    {"bun_rieu", {"Bún riêu", "Crab noodle soup", "ブンリュウ"}},
    {"bun_thit_nuong", {"Bún thịt nướng", "Grilled pork with noodles", "ブンティットヌオン"}},
    {"ca_kho_to", {"Cá kho tộ", "Caramelized clay pot fish", "カーコートー"}},
    {"canh_chua", {"Canh chua", "Sweet and sour soup", "カインチュア"}},
    {"cao_lau", {"Cao lầu", "Hoi An pork noodles", "カオラウ"}},
    {"chao_long", {"Cháo lòng", "Pork offal porridge", "チャオロン"}},
    {"com_tam", {"Cơm tấm", "Broken rice with pork", "コムタム"}},
    {"goi_cuon", {"Gỏi cuốn", "Fresh spring rolls", "生春巻き（ゴイクン）"}},
    {"hu_tieu", {"Hủ tiếu", "Southern noodle soup", "フーティウ"}},
    {"mi_quang", {"Mì Quảng", "Quang-style noodles", "ミークアン"}},
    {"nem_chua", {"Nem chua", "Fermented pork roll", "ネムチュア"}},
    {"pho", {"Phở", "Pho noodle soup", "フォー"}},
    {"xoi_xeo", {"Xôi xéo", "Turmeric sticky rice", "ソイセオ"}},
};
static const int SO_MON = sizeof(MON) / sizeof(MON[0]);
