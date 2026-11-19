"""M4: 30 sticker mon -> file .bin LVGL (RGB565A8 136x136) -> anh LittleFS -> (tuy chon) nap vao vung "spiffs" cua bo.

Chay (thu muc cong-cu):
  python -I tao_littlefs.py            # sinh ../littlefs/mon/<ma>.bin + ../build/littlefs.bin
  python -I tao_littlefs.py COM7       # sinh roi nap vao flash 0x410000 (CHI vung LittleFS cua kiosk, khong dung app)

- Anh goc: Mobile/app-v2/src/main/res/drawable-nodpi/food_<ma>.webp tren origin/main (git show, CHI DOC repo).
- Cach doi anh giong het doi_anh.py (co LANCZOS tren anh nhan san alpha) -> sticker giong ban giao dien da duyet.
- Dinh dang .bin: header lv_image_header_t 12 byte + RGB565 (W*H*2) + alpha (W*H). Firmware doc vao PSRAM (sticker.cpp).
- Vung LittleFS: partitions.csv dong "spiffs" 0x410000, 0xBE0000 (12 160 KB).
"""
import importlib.util, os, subprocess, sys, tempfile

GOC = os.path.dirname(os.path.abspath(__file__))
FW = os.path.join(GOC, "..")
REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))  # goc repo (Firmware/kiosk/cong-cu -> ../../..)
DRAW_GIT = "Mobile/app-v2/src/main/res/drawable-nodpi"
TOOLS = os.path.join(os.environ["LOCALAPPDATA"], "Arduino15", "packages", "esp32", "tools")
OFFSET, SIZE = 0x410000, 0xBE0000
CO = 136

spec = importlib.util.spec_from_file_location("doi_anh", os.path.join(GOC, "doi_anh.py"))
doi_anh = importlib.util.module_from_spec(spec)
spec.loader.exec_module(doi_anh)

MA_30 = ("banh_beo banh_bot_loc banh_can banh_canh banh_chung banh_cuon banh_duc banh_gio banh_khot banh_mi banh_pia "
         "banh_tet banh_trang_nuong banh_xeo bun_bo_hue bun_dau_mam_tom bun_mam bun_rieu bun_thit_nuong ca_kho_to canh_chua "
         "cao_lau chao_long com_tam goi_cuon hu_tieu mi_quang nem_chua pho xoi_xeo").split()


def cong_cu(ten, exe):
    goc = os.path.join(TOOLS, ten)
    for d in sorted(os.listdir(goc), reverse=True):
        p = os.path.join(goc, d, exe)
        if os.path.exists(p):
            return p
    sys.exit(f"khong thay {exe} trong {goc}")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    thuMuc = os.path.join(FW, "littlefs", "mon")
    os.makedirs(thuMuc, exist_ok=True)
    tam = tempfile.mkdtemp(prefix="sticker-")
    doi_anh.DRAW = tam
    thieu, tong = [], 0
    for ma in MA_30:
        r = subprocess.run(["git", "-C", REPO, "show", f"origin/main:{DRAW_GIT}/food_{ma}.webp"], capture_output=True)
        if r.returncode:
            thieu.append(ma)
            continue
        open(os.path.join(tam, f"food_{ma}.webp"), "wb").write(r.stdout)
        d = doi_anh.doi(f"food_{ma}.webp", CO, CO)
        doi_anh.ghi_bin(ma, CO, CO, d, thuMuc)
        tong += len(d) + 12
    print(f"{len(MA_30) - len(thieu)} sticker -> {os.path.abspath(thuMuc)} ({tong // 1024} KB)")
    if thieu:
        print("THIEU sticker (KHONG ve thay, man Ket qua se khong co hinh):", " ".join(thieu))
    os.makedirs(os.path.join(FW, "build"), exist_ok=True)
    anh = os.path.join(FW, "build", "littlefs.bin")
    subprocess.run([cong_cu("mklittlefs", "mklittlefs.exe"), "-c", os.path.join(FW, "littlefs"), "-p", "256", "-b", "4096",
                    "-s", str(SIZE), anh], check=True, capture_output=True)
    print(f"Anh LittleFS: {os.path.abspath(anh)} ({os.path.getsize(anh) // 1024} KB, vung 0x{OFFSET:X})")
    if len(sys.argv) > 1:
        cong = sys.argv[1]
        print(f"Nap LittleFS vao {cong} tai 0x{OFFSET:X} (chi vung LittleFS) ...")
        r = subprocess.run([cong_cu("esptool_py", "esptool.exe"), "--chip", "esp32s3", "--port", cong, "--baud", "921600",
                            "write_flash", f"0x{OFFSET:X}", anh], capture_output=True, text=True)
        print(r.stdout[-600:], r.stderr[-600:])
        if r.returncode:
            sys.exit("NAP LOI")


if __name__ == "__main__":
    main()
