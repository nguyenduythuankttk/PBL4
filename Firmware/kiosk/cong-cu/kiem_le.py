"""Kiem le tren 21 anh chup (chup/<man>-<nn>.png) theo yeu cau Claude chat 18/11:
  1. Le phai >= 8 px moi man (diem khac mau giay xa nhat ben phai, bo header 8 px tren cung).
  2. Nut vang (QUET MON, Quet tiep, Thu lai): le trong giua chu va mep phan vang >= 6 px moi ben.
  3. Cho co mon / Ket qua: thanh % co hien; khoang cach thanh % -> chip (Cho co mon) / -> nut (Ket qua).
Chay: python -I kiem_le.py
"""
import os
from PIL import Image

GOC = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "chup")
MAN = ["khoi-dong", "cho-trong", "cho-co-mon", "dang-quet", "ket-qua", "chua-ro", "mat-ket-noi"]
NN = ["vi", "en", "ja"]


def giay(c): return abs(c[0] - 0xF3) + abs(c[1] - 0xEE) + abs(c[2] - 0xE0) < 40
def vang(c): return abs(c[0] - 0xDC) < 30 and abs(c[1] - 0x9C) < 30 and abs(c[2] - 0x2B) < 40
def muc(c): return sum(c) < 250
def reu(c): return abs(c[0] - 0x3F) < 20 and abs(c[1] - 0x61) < 20 and abs(c[2] - 0x50) < 20


def bbox(px, f, x0, y0, x1, y1):
    xs = [x for y in range(y0, y1) for x in range(x0, x1) if f(px[x, y])]
    ys = [y for y in range(y0, y1) for x in range(x0, x1) if f(px[x, y])]
    return (min(xs), min(ys), max(xs), max(ys)) if xs else None


NUT = {"cho-trong": (190, 40, 320, 200), "ket-qua": (140, 160, 320, 235), "chua-ro": (0, 170, 320, 235)}


def main():
    loi = 0
    print("| Anh | Le phai | Le trong chu nut vang (trai / phai) | Thanh % | Ghi chu |")
    print("|---|---|---|---|---|")
    for m in MAN:
        for n in NN:
            p = os.path.join(GOC, f"{m}-{n}.png")
            im = Image.open(p).convert("RGB"); px = im.load()
            xmax = max(x for y in range(10, 240) for x in range(320) if not giay(px[x, y]))
            le = 319 - xmax
            o_le = "**%d**" % le if le < 8 else str(le)
            nut, thanh, ghi = "-", "-", []
            if le < 8: ghi.append("le phai < 8"); loi += 1
            if m in NUT:
                b = bbox(px, vang, *NUT[m])
                ink = bbox(px, muc, b[0] + 3, b[1] + 3, b[2] - 2, b[3] - 2)
                lt, lp = ink[0] - b[0], b[2] - ink[2]
                nut = f"{lt} / {lp}" + (" **<6**" if min(lt, lp) < 6 else "")
                if min(lt, lp) < 6: ghi.append("chu sat mep nut"); loi += 1
            if m in ("cho-co-mon", "ket-qua"):
                t = bbox(px, reu, 146, 60, 320, 200)
                if not t:
                    thanh = "**MAT**"; ghi.append("khong thay thanh %"); loi += 1
                else:
                    day = t[3] + 5  # + vien 3 px va le
                    if m == "cho-co-mon":
                        chip = bbox(px, muc, 140, 180, 320, 236)
                        kc = chip[1] - day
                        thanh = f"cach chip {kc} px"
                    else:
                        nb = bbox(px, vang, 140, 160, 320, 235)
                        kc = nb[1] - day
                        thanh = f"cach nut {kc} px"
                    if kc < 6: ghi.append("thanh % sat"); loi += 1
            print(f"| {m}-{n} | {o_le} | {nut} | {thanh} | {', '.join(ghi) or 'dat'} |")
    print(f"\nSo loi: {loi}")


if __name__ == "__main__":
    main()
