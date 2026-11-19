"""Gui lenh Serial toi kiosk va in phan hoi. Khong lam bo reset (tat DTR/RTS truoc khi mo cong).

Chay: python -I lenh.py COM6 "1 . 3 . . k" [--reset] [--doc 3]
  Moi tu cach nhau dau cach: 1 ky tu = gui lenh do; "." = cho 1 giay.
  --reset: reset bo truoc (RTS) de xem log khoi dong. --doc N: doc them N giay sau lenh cuoi.
"""
import argparse, sys, time
import serial


def mo(port, reset=False):
    s = serial.Serial()
    s.port, s.baudrate, s.timeout = port, 115200, 0.05
    s.dtr = False
    s.rts = False
    s.open()
    if reset:
        s.rts = True; time.sleep(0.15); s.rts = False
    return s


def doc(s, giay):
    het = time.time() + giay
    while time.time() < het:
        d = s.read(4096)
        if d:
            sys.stdout.write(d.decode("utf-8", "replace")); sys.stdout.flush()


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("port"); ap.add_argument("lenh", nargs="?", default="")
    ap.add_argument("--reset", action="store_true"); ap.add_argument("--doc", type=float, default=2)
    a = ap.parse_args()
    s = mo(a.port, a.reset)
    doc(s, 3 if a.reset else 0.3)
    for t in a.lenh.split():
        if t == ".":
            doc(s, 1)
        else:
            s.write(t.encode()); doc(s, 0.4)
    doc(s, a.doc)
    s.close()


if __name__ == "__main__":
    main()
