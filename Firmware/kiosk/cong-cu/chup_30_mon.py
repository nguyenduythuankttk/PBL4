"""Chup man Ket qua cho ca 30 mon (lenh k lan luot) va kiem tung anh:
  - le phai >= 8 px (khong chu nao tran mep), thanh % (mau reu) co hien va cach nut Quet tiep >= 6 px,
  - sticker co hien (vung x 0-140 co diem khac mau giay) - mon nao khong co sticker la LOI (khong duoc ve thay).
Anh -> ../chup/mon/<ma>-<nn>.png. Chay: python -I chup_30_mon.py COM7 [--nn "v e j"]
"""
import argparse, importlib.util, os, sys, time
from PIL import Image

GOC = os.path.dirname(os.path.abspath(__file__))
RA = os.path.join(GOC, "..", "chup", "mon")
spec = importlib.util.spec_from_file_location("chup_man", os.path.join(GOC, "chup_man.py"))
cm = importlib.util.module_from_spec(spec)
spec.loader.exec_module(cm)


def giay(c): return abs(c[0] - 0xF3) + abs(c[1] - 0xEE) + abs(c[2] - 0xE0) < 40
def vang(c): return abs(c[0] - 0xDC) < 30 and abs(c[1] - 0x9C) < 30 and abs(c[2] - 0x2B) < 40
def reu(c): return abs(c[0] - 0x3F) < 20 and abs(c[1] - 0x61) < 20 and abs(c[2] - 0x50) < 20


def bbox(px, f, x0, y0, x1, y1):
    xs = [x for y in range(y0, y1) for x in range(x0, x1) if f(px[x, y])]
    ys = [y for y in range(y0, y1) for x in range(x0, x1) if f(px[x, y])]
    return (min(xs), min(ys), max(xs), max(ys)) if xs else None


def kiem(p):
    px = Image.open(p).convert("RGB").load()
    ghi = []
    le = 319 - max(x for y in range(10, 240) for x in range(320) if not giay(px[x, y]))
    if le < 8: ghi.append(f"le phai {le}")
    t = bbox(px, reu, 146, 60, 320, 170)
    nb = bbox(px, vang, 140, 160, 320, 235)
    if not t: ghi.append("MAT thanh %")
    elif nb and nb[1] - (t[3] + 5) < 6: ghi.append(f"thanh % cach nut {nb[1] - (t[3] + 5)}")
    st = sum(1 for y in range(52, 190, 2) for x in range(0, 140, 2) if not giay(px[x, y]))
    if st < 200: ghi.append("KHONG co sticker")
    return le, ghi


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("port")
    ap.add_argument("--nn", default="v")
    ap.add_argument("--so", type=int, default=30)
    a = ap.parse_args()
    os.makedirs(RA, exist_ok=True)
    c = cm.Cong(a.port)
    loi = 0
    print("| Mon | NN | Le phai | Ket qua kiem |\n|---|---|---|---|")
    for nn in a.nn.split():
        c.gui(nn); c.doi_dong(b"NGON NGU", 3)
        for i in range(a.so):
            c.gui("k")
            d = c.doi_dong(b"MON ", 5)
            ma = (d.decode() if isinstance(d, bytes) else d).split("MON ", 1)[1].split()[0] if d else f"mon{i}"
            c.doi_dong(b"MAN ket-qua", 5)
            time.sleep(0.45)
            ten, w, h, stride, data = c.chup()
            cm.RA = RA
            p = cm.luu_png(f"{ma}-{ {'v': 'vi', 'e': 'en', 'j': 'ja'}[nn] }", w, h, stride, data)
            le, ghi = kiem(p)
            loi += len(ghi)
            print(f"| {ma} | {nn} | {le} | {', '.join(ghi) or 'dat'} |")
    c.gui("1")
    print(f"\nSo loi: {loi}")
    return 1 if loi else 0


if __name__ == "__main__":
    sys.exit(main())
