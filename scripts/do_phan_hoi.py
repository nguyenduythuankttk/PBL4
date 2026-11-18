#!/usr/bin/env python3
"""Đo thời gian phản hồi của server (trung vị / p95) cho docs/so-lieu-server.txt (đợt 5 B12).

    export PBL4_DO_EMAIL=... PBL4_DO_PASSWORD=...   # tài khoản thường dùng để đo (nên có vài check-in)
    export PBL4_DEVICE_KEY=...                       # khoá máy quét dùng để đo (máy thử, không phải máy demo)
    python3 scripts/do_phan_hoi.py --api http://localhost:8080 --frame anh-mon.jpg [--n 200]

- Mỗi API: 5 lần chạy nóng (không tính) rồi n lần liên tiếp trên 1 kết nối giữ sống, đo từ lúc gửi tới lúc đọc xong
  thân phản hồi ở phía client. In bảng: API, số lần, trung vị, p95, số lần lỗi (mã khác 2xx).
- POST /devices/frames gồm cả thời gian AI chạy model (Go chuyển khung sang AI rồi chờ). Ảnh của cùng 1 món lặp lại
  thì AI chốt món, Go lưu lượt quét cho máy đó: đo xong dọn bằng
  go run ./cmd/demo-data --reset --emails <email đo> --devices <mã máy đo> (rồi --apply).
- Mỗi lần đăng nhập tạo 1 refresh token cho tài khoản đo. Không in email / mật khẩu / khoá / token.
- Chỉ dùng thư viện chuẩn (như nhap_mon.py), chạy được trên macOS / Windows.
"""
import argparse
import http.client
import json
import math
import os
import statistics
import sys
import time
import urllib.parse


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--api", default="http://localhost:8080")
    ap.add_argument("--n", type=int, default=200)
    ap.add_argument("--frame", help="ảnh JPEG 1 món (đo POST /devices/frames)")
    ap.add_argument("--lat", type=float, default=16.0544)
    ap.add_argument("--lng", type=float, default=108.2022)
    a = ap.parse_args()
    email, password, key = (os.environ.get(k, "") for k in ("PBL4_DO_EMAIL", "PBL4_DO_PASSWORD", "PBL4_DEVICE_KEY"))
    if not (email and password):
        sys.exit("Thiếu PBL4_DO_EMAIL / PBL4_DO_PASSWORD")
    u = urllib.parse.urlparse(a.api)
    conn = http.client.HTTPConnection(u.hostname, u.port or 80, timeout=60)

    def call(method, path, body=None, headers=None):
        h = {"Accept": "application/json", **(headers or {})}
        if isinstance(body, dict):
            body, h["Content-Type"] = json.dumps(body).encode(), "application/json"
        t0 = time.perf_counter()
        conn.request(method, "/api/v1" + path, body=body, headers=h)
        r = conn.getresponse()
        data = r.read()
        return (time.perf_counter() - t0) * 1000, r.status, data

    ms, st, data = call("POST", "/auth/login", {"email": email, "password": password})
    if st != 200:
        sys.exit(f"Đăng nhập tài khoản đo lỗi: {st}")
    bearer = {"Authorization": "Bearer " + json.loads(data)["access_token"]}
    food = json.loads(call("GET", "/foods?size=1")[2])["items"][0]["food_id"]
    jobs = [
        ("POST /auth/login", lambda: call("POST", "/auth/login", {"email": email, "password": password})),
        ("GET /foods?lang=en", lambda: call("GET", "/foods?lang=en")),
        (f"GET /foods/{food}", lambda: call("GET", f"/foods/{food}")),
        (f"GET /foods/{food}/recommend-stores (N8)",
         lambda: call("GET", f"/foods/{food}/recommend-stores?lat={a.lat}&lng={a.lng}&limit=5")),
        ("GET /checkins", lambda: call("GET", "/checkins", headers=bearer)),
    ]
    if key:
        dev = {"X-Device-Key": key}
        jobs.append(("GET /devices/me/latest", lambda: call("GET", "/devices/me/latest", headers=dev)))
        if a.frame:
            jpeg = open(a.frame, "rb").read()
            jobs.append(("POST /devices/frames (gồm AI)",
                         lambda: call("POST", "/devices/frames", jpeg, {**dev, "Content-Type": "image/jpeg"})))
    print(f"{'API':45} {'lần':>5} {'trung vị':>10} {'p95':>10} {'lỗi':>5}")
    for name, fn in jobs:
        for _ in range(5):
            fn()
        times, errors = [], 0
        for _ in range(a.n):
            ms, st, _ = fn()
            times.append(ms)
            errors += not 200 <= st < 300
        times.sort()
        p95 = times[math.ceil(0.95 * len(times)) - 1]
        print(f"{name:45} {a.n:>5} {statistics.median(times):>8.1f}ms {p95:>8.1f}ms {errors:>5}")


if __name__ == "__main__":
    main()
