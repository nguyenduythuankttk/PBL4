"""Tao kiosk_fw/lv_conf.h tu lv_conf_template.h cua LVGL 9.2.2 (chi doi cac dong ghi duoi), roi chep sang
thu muc thu vien Arduino (D:\\DevData\\Arduino\\libraries\\lv_conf.h) - noi LVGL tim lv_conf.h khi bien dich bang
Arduino IDE / arduino-cli. Chay lai moi khi sua bang DOI ben duoi.

Chay: python -I cai_lv_conf.py
"""
import os, re, shutil, sys

GOC = os.path.dirname(os.path.abspath(__file__))
LIB = r"D:\DevData\Arduino\libraries"
MAU = os.path.join(LIB, "lvgl", "lv_conf_template.h")
RA = os.path.join(GOC, "..", "kiosk_fw", "lv_conf.h")

# (mau regex tren 1 dong, thay bang) - moi dong phai khop DUNG 1 lan
DOI = [
    (r"^#if 0 /\*Set it to \"1\" to enable content\*/", "#if 1 /*SAN kiosk: da bat*/"),
    # Bo nho: dung malloc cua ESP32 (khoi lon tu dong vao PSRAM) thay cho vung nho rieng cua LVGL
    (r"^#define LV_USE_STDLIB_MALLOC .*", "#define LV_USE_STDLIB_MALLOC    LV_STDLIB_CLIB"),
    (r"^#define LV_USE_STDLIB_STRING .*", "#define LV_USE_STDLIB_STRING    LV_STDLIB_CLIB"),
    (r"^#define LV_USE_STDLIB_SPRINTF .*", "#define LV_USE_STDLIB_SPRINTF   LV_STDLIB_CLIB"),
    # Lam tuoi moi 16 ms (toi da ~60 khung/giay; that te bi gioi han boi SPI)
    (r"^#define LV_DEF_REFR_PERIOD  33 .*", "#define LV_DEF_REFR_PERIOD  16      /*[ms]*/"),
    # Font: bo Montserrat, dung font tu tao (cong-cu/tao_font.py)
    (r"^#define LV_FONT_MONTSERRAT_14 1", "#define LV_FONT_MONTSERRAT_14 0"),
    (r"^#define LV_FONT_CUSTOM_DECLARE$", "#define LV_FONT_CUSTOM_DECLARE LV_FONT_DECLARE(font_r_14m)"),
    (r"^#define LV_FONT_DEFAULT &lv_font_montserrat_14", "#define LV_FONT_DEFAULT &font_r_14m"),
    # Tu ve style theo SAN, khong dung theme mac dinh (nut xanh, bong do)
    (r"^#define LV_USE_THEME_DEFAULT 1", "#define LV_USE_THEME_DEFAULT 0"),
    # Chup man qua Serial (lenh p)
    (r"^#define LV_USE_SNAPSHOT 0", "#define LV_USE_SNAPSHOT 1"),
]


def main():
    s = open(MAU, encoding="utf-8-sig").read().splitlines()
    for mau, moi in DOI:
        hit = [i for i, l in enumerate(s) if re.match(mau, l)]
        if len(hit) != 1:
            print(f"!! mau '{mau}' khop {len(hit)} dong (can 1)"); sys.exit(1)
        s[hit[0]] = moi
    dau = ("/* lv_conf.h cho man kiosk SAN - sinh boi cong-cu/cai_lv_conf.py tu lv_conf_template.h (LVGL 9.2.2).\n"
           " * Khong sua tay: sua bang DOI trong cai_lv_conf.py roi chay lai. */\n")
    open(RA, "w", encoding="utf-8", newline="\n").write(dau + "\n".join(s) + "\n")
    shutil.copyfile(RA, os.path.join(LIB, "lv_conf.h"))
    print("da ghi", os.path.abspath(RA), "va chep sang", os.path.join(LIB, "lv_conf.h"))


if __name__ == "__main__":
    main()
