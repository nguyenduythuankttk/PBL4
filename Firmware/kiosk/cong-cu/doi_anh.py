"""Doi hinh .webp cua app sang anh LVGL 9 dinh dang RGB565A8 (co kenh trong suot), chay lai duoc.

Moi hinh -> kiosk_fw/src/images/img_<ten>.c + khai bao trong kiosk_fw/images.h.
RGB565A8 = mat phang RGB565 (W*H*2 byte, little-endian) roi mat phang alpha (W*H byte) => 3 byte / diem.
Co anh bang LANCZOS tren anh "nhan san alpha" (premultiplied) de mep khong bi vien toi.

Chay: python -I doi_anh.py
Them mon: them dong vao DANH_SACH (food_<ma>.webp, mon_<ma>, 136, 136).
Dang .bin cho LittleFS (30 mon): xem ham ghi_bin() - chua dung o dot nay.
"""
import os, struct, sys
from PIL import Image

GOC = os.path.dirname(os.path.abspath(__file__))
UI = os.path.join(GOC, "..", "kiosk_fw")  # ban sao firmware (KHONG ghi vao giao-dien-lvgl/kiosk_ui da duyet)
RA = os.path.join(UI, "src", "images")
DRAW = r"D:\09062026\Wang\PBL4-repo\Mobile\app-v2\src\main\res\drawable-nodpi"

# (file goc, ten, rong, cao)  - kich thuoc hien thi da chot theo mockup / file giao viec muc 5
DANH_SACH = [
    ("bump_logo.webp", "logo_96", 96, 96),               # Khoi dong
    ("bump_logo.webp", "logo_76", 76, 76),               # Cho (trong)
    ("ic_camera.webp", "may_anh_32", 32, 32),            # nut QUET MON
    ("ic_stopwatch_blank.webp", "dong_ho", 72, 82),      # Dang quet (so ve bang chu)
    ("illus_confused.webp", "chua_ro", 110, 135),        # Chua ro
    ("illus_plug_unplugged.webp", "rut_phich", 128, 73), # Mat ket noi
    ("ic_sync.webp", "xoay", 40, 40),                    # Mat ket noi (quay bang code)
    ("food_bun_bo_hue.webp", "mon_bun_bo_hue", 136, 136),
    ("food_pho.webp", "mon_pho", 136, 136),
    ("food_banh_mi.webp", "mon_banh_mi", 136, 136),
]


def doi(src, w, h):
    im = Image.open(os.path.join(DRAW, src)).convert("RGBA")
    im = im.convert("RGBa").resize((w, h), Image.LANCZOS).convert("RGBA")
    rgb, a = bytearray(), bytearray()
    raw = im.tobytes()
    for i in range(0, len(raw), 4):
        r, g, b, al = raw[i], raw[i + 1], raw[i + 2], raw[i + 3]
        v = ((r & 0xF8) << 8) | ((g & 0xFC) << 3) | (b >> 3)
        rgb += struct.pack("<H", v)
        a.append(al)
    return bytes(rgb + a)


def ghi_c(ten, w, h, data):
    p = os.path.join(RA, f"img_{ten}.c")
    with open(p, "w", encoding="utf-8") as f:
        f.write(f"// Sinh boi cong-cu/doi_anh.py - khong sua tay. {w}x{h} RGB565A8, {len(data)} byte\n")
        f.write('#include "lvgl.h"\n\n')
        f.write(f"static const uint8_t img_{ten}_map[] = {{\n")
        for i in range(0, len(data), 24):
            f.write("  " + ",".join(f"0x{b:02x}" for b in data[i:i + 24]) + ",\n")
        f.write("};\n\n")
        f.write(f"const lv_image_dsc_t img_{ten} = {{\n")
        f.write("  .header = {.magic = LV_IMAGE_HEADER_MAGIC, .cf = LV_COLOR_FORMAT_RGB565A8, .flags = 0,\n")
        f.write(f"             .w = {w}, .h = {h}, .stride = {w * 2}}},\n")
        f.write(f"  .data_size = sizeof(img_{ten}_map),\n")
        f.write(f"  .data = img_{ten}_map,\n}};\n")
    return p


def ghi_bin(ten, w, h, data, thu_muc):
    """Cho 30 mon (dot sau): file .bin = header lv_image_header_t 12 byte + du lieu, de trong LittleFS,
    nap vao PSRAM khi can bang lv_image_set_src(img, "A:/mon_<ma>.bin") (can bat LV_USE_FS_ARDUINO_ESP_LITTLEFS)."""
    magic, cf = 0x19, 0x14  # LV_IMAGE_HEADER_MAGIC, LV_COLOR_FORMAT_RGB565A8
    hdr = struct.pack("<BBHHHHH", magic, cf, 0, w, h, w * 2, 0)
    with open(os.path.join(thu_muc, f"{ten}.bin"), "wb") as f:
        f.write(hdr + data)


def main():
    os.makedirs(RA, exist_ok=True)
    tong = 0
    with open(os.path.join(UI, "images.h"), "w", encoding="utf-8") as h:
        h.write("// Sinh boi cong-cu/doi_anh.py - khong sua tay.\n#pragma once\n#include <lvgl.h>\n")
        h.write("#ifdef __cplusplus\nextern \"C\" {\n#endif\n")
        for src, ten, w, hh in DANH_SACH:
            d = doi(src, w, hh)
            ghi_c(ten, w, hh, d)
            tong += len(d)
            h.write(f"extern const lv_image_dsc_t img_{ten};  // {w}x{hh}, {len(d)} byte\n")
            print(f"  img_{ten}: {w}x{hh} {len(d)} byte  <- {src}")
        h.write("#ifdef __cplusplus\n}\n#endif\n")
    print(f"tong {tong} byte ({tong // 1024} KB)")


if __name__ == "__main__":
    main()
