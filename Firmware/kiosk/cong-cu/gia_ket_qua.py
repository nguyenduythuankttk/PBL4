"""M6: gia ket qua nhan dien cho kiosk KHI CHUA CO CAMERA - gui nhu AI service (reporter.py) gui.

POST /api/v1/devices/recognitions (docs/api-thay-doi-11-2026.txt muc 4), header X-Device-Key, multipart:
  image (JPEG), predictions (JSON top-5 [{label, confidence}]), frames_confirmed.
Key doc tu bien moi truong PBL4_DEVICE_KEY (CUNG key voi kiosk_fw/secrets.h -> server gan scan vao dung thiet bi kiosk).
Script KHONG in key ra man hinh.

Cach thu (PowerShell, thu muc cong-cu):
  $env:PBL4_DEVICE_KEY = "<key kiosk>"          # go tay, khong luu vao file
  python -I gia_ket_qua.py --cho-quet                     # doi kiosk bam Quet roi gui bun bo Hue 93% sau 2 s
  python -I gia_ket_qua.py --cho-quet --mon pho --conf 0.88
  python -I gia_ket_qua.py --cho-quet --conf 0.41         # duoi nguong 0.6 -> kiosk hien Chua ro (recognized=false)
  python -I gia_ket_qua.py --mon banh_xeo                 # gui ngay, khong doi
  Thu "Chua ro do het gio": bam Quet tren kiosk va KHONG chay script -> sau timeout_s (8 s) + 3 s kiosk hien Chua ro.
Tuy chon: --server (mac dinh $env:PBL4_GO_URL hoac http://127.0.0.1:8080), --tre (giay cho sau khi thay scanning),
          --anh <file.jpg> (mac dinh: sticker mon do lay tu repo, doi sang JPEG).
"""
import argparse, io, json, os, subprocess, sys, time, urllib.error, urllib.request, uuid

REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))  # goc repo (Firmware/kiosk/cong-cu -> ../../..)
KHAC = ["pho", "bun_rieu", "hu_tieu", "mi_quang", "banh_canh", "com_tam"]  # mon phu cho top-5 gia


def goi(url, key, method="GET", body=None, ctype=None):
    rq = urllib.request.Request(url, data=body, method=method)
    rq.add_header("X-Device-Key", key)
    if ctype:
        rq.add_header("Content-Type", ctype)
    try:
        with urllib.request.urlopen(rq, timeout=10) as r:
            return r.status, r.read().decode("utf-8", "replace")
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode("utf-8", "replace")


def anh_mau(mon, file):
    if file:
        return open(file, "rb").read()
    from PIL import Image
    r = subprocess.run(["git", "-C", REPO, "show", f"origin/main:Mobile/app-v2/src/main/res/drawable-nodpi/food_{mon}.webp"],
                       capture_output=True)
    if r.returncode:
        im = Image.new("RGB", (320, 240), (243, 238, 224))
    else:
        im = Image.open(io.BytesIO(r.stdout)).convert("RGBA")
        nen = Image.new("RGB", im.size, (243, 238, 224))
        nen.paste(im, mask=im.split()[3])
        im = nen
    b = io.BytesIO()
    im.save(b, "JPEG", quality=85)
    return b.getvalue()


def multipart(truong, anh):
    ranh = uuid.uuid4().hex
    out = io.BytesIO()
    for k, v in truong.items():
        out.write(f"--{ranh}\r\nContent-Disposition: form-data; name=\"{k}\"\r\n\r\n{v}\r\n".encode())
    out.write(f"--{ranh}\r\nContent-Disposition: form-data; name=\"image\"; filename=\"khung.jpg\"\r\n"
              "Content-Type: image/jpeg\r\n\r\n".encode())
    out.write(anh)
    out.write(f"\r\n--{ranh}--\r\n".encode())
    return out.getvalue(), f"multipart/form-data; boundary={ranh}"


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("--server", default=os.environ.get("PBL4_GO_URL", "http://127.0.0.1:8080"))
    ap.add_argument("--mon", default="bun_bo_hue", help="label mon (1 trong 30 ma)")
    ap.add_argument("--conf", type=float, default=0.93)
    ap.add_argument("--frames", type=int, default=5)
    ap.add_argument("--cho-quet", action="store_true", help="doi kiosk bam Quet (me/latest = scanning) roi moi gui")
    ap.add_argument("--tre", type=float, default=2.0)
    ap.add_argument("--anh")
    a = ap.parse_args()
    key = os.environ.get("PBL4_DEVICE_KEY", "")
    if not key:
        sys.exit("Thieu bien moi truong PBL4_DEVICE_KEY (key cua thiet bi kiosk).")
    goc = a.server.rstrip("/") + "/api/v1"

    if a.cho_quet:
        print("Doi kiosk bam Quet (Ctrl+C de thoat)...")
        while True:
            ma, than = goi(goc + "/devices/me/latest", key)
            if ma == 401:
                sys.exit("401: key sai / khong phai key cua kiosk.")
            if ma == 200 and json.loads(than).get("status") == "scanning":
                print(f"Kiosk dang quet -> gui sau {a.tre} s")
                time.sleep(a.tre)
                break
            time.sleep(0.3)

    con = max(0.0, 1.0 - a.conf)
    preds = [{"label": a.mon, "confidence": round(a.conf, 4)}]
    for i, m in enumerate([m for m in KHAC if m != a.mon][:4]):
        preds.append({"label": m, "confidence": round(con * (0.5 ** (i + 1)), 4)})
    body, ctype = multipart({"predictions": json.dumps(preds), "frames_confirmed": str(a.frames)}, anh_mau(a.mon, a.anh))
    ma, than = goi(goc + "/devices/recognitions", key, "POST", body, ctype)
    print(f"POST /devices/recognitions -> {ma}")
    try:
        j = json.loads(than)
        print(f"  scan_id={j.get('scan_id')} recognized={j.get('recognized')} threshold={j.get('threshold')} "
              f"top1={(j.get('results') or [{}])[0].get('food_name')}")
    except Exception:
        print("  ", than[:300])
    return 0 if ma in (200, 201) else 1


if __name__ == "__main__":
    sys.exit(main())
