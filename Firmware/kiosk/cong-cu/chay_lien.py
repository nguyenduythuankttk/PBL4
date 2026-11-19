"""K-13: chay lien kiosk voi server gia (may_chu_gia.py) - quet tu dong, ghi RAM, dem loi / khoi dong lai.

Chay (thu muc cong-cu, kiosk o che do THAT, server gia dang chay):
  python -I chay_lien.py COM7 --phut 65 --chu-ky 90
Moi chu ky gui lenh 'q' (bam Quet), xoay vong 3 kieu:
  1. co ket qua: sau khi thay "MAN dang-quet" 1,5 s goi gia_ket_qua.py (mon ngau nhien, 0.8-0.97) -> mong "MAN ket-qua"
  2. duoi nguong: gia_ket_qua.py --conf 0.41 -> mong "MAN chua-ro"
  3. het gio: khong gui gi -> mong "MAN chua-ro" sau ~11 s
Moi 10 phut gui 'r' + 'n' (RAM trong, khoi lon nhat, khoi nho nhat sau cac lan goi HTTP).
Dem: lan khoi dong lai (thay "=== Kiosk SAN"), "Brownout", "MAT KET NOI", ket qua sai mong doi, mat cong COM.
Log: ../build/chay_lien.log ; tom tat in cuoi.
"""
import argparse, os, random, re, subprocess, sys, time
import serial

GOC = os.path.dirname(os.path.abspath(__file__))
LOG = os.path.join(GOC, "..", "build", "chay_lien.log")
MON = ["bun_bo_hue", "pho", "banh_mi", "mi_quang", "com_tam", "banh_xeo", "goi_cuon", "cao_lau", "hu_tieu", "bun_rieu"]


class K:
    def __init__(s, port):
        s.port, s.s, s.buf, s.matCong = port, None, "", 0
        s.mo()

    def mo(s):
        for _ in range(60):
            try:
                s.s = serial.Serial(); s.s.port, s.s.baudrate, s.s.timeout = s.port, 115200, 0.05
                s.s.dtr = s.s.rts = False; s.s.open(); return
            except Exception:
                time.sleep(2)
        raise SystemExit("khong mo lai duoc cong")

    def doc(s, giay, cho=None):
        het, out = time.time() + giay, ""
        while time.time() < het:
            try:
                d = s.s.read(4096)
            except Exception:
                s.matCong += 1; ghi(f"!! mat cong COM, mo lai (lan {s.matCong})"); s.mo(); continue
            if d:
                t = d.decode("utf-8", "replace"); out += t
                if cho and any(c in out for c in cho): break
        return out

    def gui(s, c):
        try:
            s.s.write(c.encode())
        except Exception:
            s.matCong += 1; s.mo(); s.s.write(c.encode())


def ghi(x):
    dong = f"{time.strftime('%H:%M:%S')} {x}"
    print(dong, flush=True)
    open(LOG, "a", encoding="utf-8").write(dong + "\n")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("port"); ap.add_argument("--phut", type=float, default=65); ap.add_argument("--chu-ky", type=float, default=90)
    ap.add_argument("--server", default="http://127.0.0.1:8080")
    a = ap.parse_args()
    os.makedirs(os.path.dirname(LOG), exist_ok=True)
    k = K(a.port)
    dem = {"quet": 0, "dung": 0, "sai": 0, "khoi_dong_lai": 0, "brownout": 0, "mat_ket_noi": 0}
    tg = []  # thoi gian q -> ket qua (kieu 1)
    ram = []
    t0 = time.time(); tRam = 0; i = 0
    ghi(f"BAT DAU chay lien {a.phut} phut, chu ky {a.chu_ky} s")
    while time.time() - t0 < a.phut * 60:
        if time.time() - tRam >= 600 or tRam == 0:
            tRam = time.time(); k.gui("r"); k.gui("n"); o = k.doc(3)
            m1 = re.search(r"RAM trong con (\d+) KB \(khoi lon nhat (\d+) KB\)", o)
            m2 = re.search(r"nho nhat sau cac lan goi HTTP (\S+)", o)
            ram.append((round((time.time() - t0) / 60), m1.group(1) if m1 else "?", m1.group(2) if m1 else "?", m2.group(1) if m2 else "?"))
            ghi(f"RAM: con {ram[-1][1]} KB, khoi lon nhat {ram[-1][2]} KB, nho nhat sau HTTP {ram[-1][3]} KB")
        kieu = i % 3 + 1; i += 1; dem["quet"] += 1
        tq = time.time(); k.gui("q")
        o = k.doc(5, ["MAN dang-quet"])
        if "MAN dang-quet" not in o:
            dem["sai"] += 1; ghi(f"#{i} kieu {kieu}: KHONG vao Dang quet. Serial: {o[-200:]!r}")
        else:
            env = dict(os.environ, PBL4_DEVICE_KEY="kiosk-gia-12345678")
            if kieu == 1:
                time.sleep(1.5); subprocess.run([sys.executable, "-I", "gia_ket_qua.py", "--server", a.server, "--mon", random.choice(MON),
                                                 "--conf", f"{random.uniform(0.8, 0.97):.2f}"], env=env, capture_output=True, cwd=GOC)
            elif kieu == 2:
                time.sleep(1.5); subprocess.run([sys.executable, "-I", "gia_ket_qua.py", "--server", a.server, "--conf", "0.41"],
                                                env=env, capture_output=True, cwd=GOC)
            o += k.doc(20, ["MAN ket-qua", "MAN chua-ro", "MAN mat-ket-noi"])
            mong = "MAN ket-qua" if kieu == 1 else "MAN chua-ro"
            if mong in o:
                dem["dung"] += 1
                if kieu == 1: tg.append(time.time() - tq)
                ghi(f"#{i} kieu {kieu}: dat ({mong}, {time.time() - tq:.1f} s)")
            else:
                dem["sai"] += 1; ghi(f"#{i} kieu {kieu}: SAI, mong {mong}. Duoi log: {o[-300:]!r}")
        for tu, khoa in (("=== Kiosk SAN", "khoi_dong_lai"), ("Brownout", "brownout"), ("MAT KET NOI", "mat_ket_noi")):
            if tu in o: dem[khoa] += o.count(tu); ghi(f"!! {khoa}")
        con = a.chu_ky - (time.time() - tq)
        if con > 0:
            o = k.doc(con)
            for tu, khoa in (("=== Kiosk SAN", "khoi_dong_lai"), ("Brownout", "brownout"), ("MAT KET NOI", "mat_ket_noi")):
                if tu in o: dem[khoa] += o.count(tu); ghi(f"!! {khoa} (luc nghi)")
    k.gui("r"); k.gui("n"); o = k.doc(3)
    ghi("TOM TAT: " + ", ".join(f"{a}={b}" for a, b in dem.items()) + f", mat_cong={k.matCong}")
    if tg: ghi(f"q -> Ket qua: TB {sum(tg)/len(tg):.2f} s, nho {min(tg):.2f}, lon {max(tg):.2f} ({len(tg)} lan)")
    ghi("RAM (phut, con KB, khoi lon nhat KB, nho nhat sau HTTP KB): " + str(ram))
    ghi("Cuoi: " + " | ".join(l for l in o.splitlines() if "RAM" in l or "khoi" in l))


if __name__ == "__main__":
    main()
