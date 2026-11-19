"""Cham DO NET anh camera (phuong sai Laplacian vung giua anh): so CANG LON = CANG NET. Dung khi lay net bang tay.
Chay: python -I do_net.py ../chup/t1/net-*.jpg      (in diem tung anh, anh net nhat danh dau *)
Chi so sanh cac anh chup CUNG vat, CUNG anh sang, CUNG khoang cach.
"""
import sys
from PIL import Image, ImageFilter, ImageStat


def diem(p):
    im = Image.open(p).convert("L")
    w, h = im.size
    giua = im.crop((w // 4, h // 4, 3 * w // 4, 3 * h // 4))  # vung giua (to anh in dat o day)
    lap = giua.filter(ImageFilter.Kernel((3, 3), [0, 1, 0, 1, -4, 1, 0, 1, 0], 1, 128))
    return ImageStat.Stat(lap).var[0]


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    kq = [(p, diem(p)) for p in sys.argv[1:]]
    tot = max(kq, key=lambda x: x[1])[0] if kq else None
    for p, d in kq:
        print(f"{'*' if p == tot else ' '} {d:8.1f}  {p}")


if __name__ == "__main__":
    main()
