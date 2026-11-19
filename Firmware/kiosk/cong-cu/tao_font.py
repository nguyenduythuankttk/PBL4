"""Tao font LVGL cho man kiosk SAN (chay lai duoc).

1. Tach ban TINH tu font bien thien (Roboto Condensed cua app, Noto Sans JP) bang fontTools varLib.instancer.
2. Lay danh sach chu Nhat dang dung trong kiosk_fw/chuoi.h (moi ky tu >= U+3000) + toan bo katakana.
3. Goi lv_font_conv (4 bpp, khong nen) cho tung co; font Roboto tro .fallback sang font Noto JP cung co.

Chay:  python -I tao_font.py
Can:   pip install fonttools ; npm lv_font_conv o D:\\DevData\\lv_font_conv ; Noto Sans JP o D:\\DevData\\fonts-tai-ve
"""
import os, re, subprocess, sys
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

GOC = os.path.dirname(os.path.abspath(__file__))
UI = os.path.join(GOC, "..", "kiosk_fw")  # ban sao firmware (KHONG ghi vao giao-dien-lvgl/kiosk_ui da duyet)
RA = os.path.join(UI, "src", "fonts")
TINH = os.path.join(GOC, "..", "..", "giao-dien-lvgl", "font-tinh")  # font tinh tach san (chi doc)
ROBOTO_VAR = os.path.join(os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "..")), "Mobile", "app-v2", "src", "main", "res", "font", "roboto_condensed.ttf")
NOTO_VAR = r"D:\DevData\fonts-tai-ve\NotoSansJP-wght.ttf"
LVFC = r"D:\DevData\lv_font_conv\node_modules\.bin\lv_font_conv.cmd"

# Latin + tieng Viet (file giao viec muc 4) + dau "…" (U+2026) dung trong "Dang thu lai…"
DAI_LATIN = ["0x20-0x7E", "0xA0-0xFF", "0x100-0x17F", "0x1A0-0x1B0", "0x1EA0-0x1EF9", "0x2026"]
KATAKANA = "0x30A0-0x30FF"

# (ten, kieu, co): kieu B = Bold 700, M = Medium 500
# 20b (18/11): chu tren nut khi 24 khong du le trong 6 px (vd. 「スキャン」 tren nut QUET MON 100 px)
CO = [("34b", "B", 34), ("28b", "B", 28), ("24b", "B", 24), ("20b", "B", 20), ("16m", "M", 16), ("14m", "M", 14)]
# Chu "SAN" lon (logo chu): chi 3 ky tu, khong can tieng Nhat
SAN = [("san62b", 62), ("san56b", 56)]  # 62: vua khoang trong giua logo va nut QUET MON (72 bi de, do 17/11)


def tach_tinh(src, wght, dst):
    if os.path.exists(dst) and os.path.getmtime(dst) > os.path.getmtime(src):
        return dst
    f = TTFont(src)
    instancer.instantiateVariableFont(f, {"wght": wght}, inplace=True)
    f.save(dst)
    print("  tach", os.path.basename(dst))
    return dst


def chu_nhat():
    s = "".join(open(os.path.join(UI, f), encoding="utf-8").read() for f in ("chuoi.h", "mon.h"))  # ca ten 30 mon (D1)
    s = re.sub(r"//.*", "", s)  # bo chu thich
    return "".join(sorted({c for c in s if ord(c) >= 0x3000}))


def lv_font_conv(args, out):
    cmd = [LVFC, "--bpp", "4", "--format", "lvgl", "--no-compress", "--lv-include", "lvgl.h", "-o", out] + args
    r = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8")
    if r.returncode:
        print(r.stdout, r.stderr); sys.exit(1)


def lam_const(path, ten):
    """lv_font_conv 1.5.2 viet `#if LV_VERSION_CHECK(8, 0, 0) const lv_font_t ... #else lv_font_t ...`.
    Voi LVGL 9 macro nay = false -> font khong const, va khong khop LV_FONT_DECLARE (const). Sua thanh const."""
    s = open(path, encoding="utf-8").read()
    cu = f"#if LV_VERSION_CHECK(8, 0, 0)\nconst lv_font_t {ten} = {{\n#else\nlv_font_t {ten} = {{\n#endif\n"
    if cu not in s:
        print("!! khong tim thay khoi khai bao font trong", path); sys.exit(1)
    open(path, "w", encoding="utf-8").write(s.replace(cu, f"const lv_font_t {ten} = {{\n"))


def gan_fallback(path, ten_jp):
    """lv_font_conv 1.5.2 khong co tuy chon fallback -> chen tay."""
    s = open(path, encoding="utf-8").read()
    moc = "    .dsc = &font_dsc"
    if s.count(moc) != 1:
        print("!! khong tim thay dung 1 dong '.dsc = &font_dsc' trong", path); sys.exit(1)
    s = s.replace(moc, f"    .fallback = &{ten_jp},     /*chu Nhat: Noto Sans JP cung co*/\n" + moc)
    s = s.replace("/*-----------------\n *  PUBLIC FONT", f"extern const lv_font_t {ten_jp};\n\n/*-----------------\n *  PUBLIC FONT", 1)
    open(path, "w", encoding="utf-8").write(s)


def main():
    sys.stdout.reconfigure(encoding="utf-8")  # in duoc chu Nhat tren console Windows
    os.makedirs(RA, exist_ok=True); os.makedirs(TINH, exist_ok=True)
    print("1. Tach font tinh")
    rb = {"B": tach_tinh(ROBOTO_VAR, 700, os.path.join(TINH, "RobotoCondensed-Bold.ttf")),
          "M": tach_tinh(ROBOTO_VAR, 500, os.path.join(TINH, "RobotoCondensed-Medium.ttf"))}
    jp = {"B": tach_tinh(NOTO_VAR, 700, os.path.join(TINH, "NotoSansJP-Bold.ttf")),
          "M": tach_tinh(NOTO_VAR, 500, os.path.join(TINH, "NotoSansJP-Medium.ttf"))}
    sym = chu_nhat()
    print(f"2. Chu Nhat lay tu chuoi.h ({len(sym)}): {sym}")
    print("3. lv_font_conv")
    khai_bao = []
    for ten, kieu, co in CO:
        t_jp, t_r = f"font_jp_{ten}", f"font_r_{ten}"
        f_jp, f_r = os.path.join(RA, t_jp + ".c"), os.path.join(RA, t_r + ".c")
        lv_font_conv(["--size", str(co), "--font", jp[kieu], "-r", KATAKANA, "--symbols", sym], f_jp)
        lv_font_conv(["--size", str(co), "--font", rb[kieu]] + sum((["-r", d] for d in DAI_LATIN), []), f_r)
        lam_const(f_jp, t_jp); lam_const(f_r, t_r)
        gan_fallback(f_r, t_jp)
        khai_bao += [t_r, t_jp]
        print(f"  {t_r}.c {os.path.getsize(f_r)//1024} KB + {t_jp}.c {os.path.getsize(f_jp)//1024} KB")
    for ten, co in SAN:
        f = os.path.join(RA, f"font_{ten}.c")
        lv_font_conv(["--size", str(co), "--font", rb["B"], "--symbols", "SAN"], f)
        lam_const(f, f"font_{ten}")
        khai_bao.append(f"font_{ten}")
    with open(os.path.join(UI, "fonts.h"), "w", encoding="utf-8") as h:
        h.write("// Sinh boi cong-cu/tao_font.py - khong sua tay.\n#pragma once\n#include <lvgl.h>\n")
        h.write("#ifdef __cplusplus\nextern \"C\" {\n#endif\n")
        for t in khai_bao:
            h.write(f"extern const lv_font_t {t};\n")
        h.write("#ifdef __cplusplus\n}\n#endif\n")
    print("xong:", RA)


if __name__ == "__main__":
    main()
