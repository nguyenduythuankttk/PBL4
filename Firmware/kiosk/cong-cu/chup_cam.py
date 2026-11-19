"""T1: chup anh camera OV5640 qua Serial (sketch test/t1_camera) va luu JPEG. Khong reset bo.

Chay (thu muc cong-cu):
  python -I chup_cam.py COM7 h110          # 1 anh -> ../t1/h110.jpg
  python -I chup_cam.py COM7 h110 --lenh f # gui them lenh truoc khi chup (vd. f doi kich thuoc khung)
"""
import argparse, os, sys, time, zlib
import serial

GOC = os.path.dirname(os.path.abspath(__file__))
RA = os.path.join(GOC, "..", "t1")


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("port")
    ap.add_argument("ten")
    ap.add_argument("--lenh", default="")
    a = ap.parse_args()
    s = serial.Serial()
    s.port, s.baudrate, s.timeout = a.port, 115200, 0.05
    s.dtr = False
    s.rts = False
    s.open()
    s.read(65536)
    for c in a.lenh:
        s.write(c.encode()); time.sleep(0.8); sys.stdout.write(s.read(4096).decode("utf-8", "replace"))
    s.write(b"c")
    buf = b""
    het = time.time() + 20
    while time.time() < het and b"\nJPG " not in buf:
        buf += s.read(4096)
    if b"\nJPG " not in buf:
        print("!! khong thay anh. Serial tra ve:", buf.decode("utf-8", "replace")[-400:]); return 1
    dau, sau = buf.split(b"\nJPG ", 1)
    while b"\n" not in sau:
        sau += s.read(256)
    dong, data = sau.split(b"\n", 1)
    n, crc, w, h = dong.decode().split()
    n, crc = int(n), int(crc, 16)
    while len(data) < n and time.time() < het:
        data += s.read(n - len(data))
    data = data[:n]
    if len(data) != n or (zlib.crc32(data) & 0xFFFFFFFF) != crc:
        print(f"!! anh loi: nhan {len(data)}/{n} byte, CRC sai"); return 1
    os.makedirs(RA, exist_ok=True)
    p = os.path.join(RA, a.ten + ".jpg")
    open(p, "wb").write(data)
    print(f"Da luu {os.path.abspath(p)} ({w}x{h}, {n} byte)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
