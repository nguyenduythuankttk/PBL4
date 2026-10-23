"""Nhập đủ 30 món của model vào backend Go (bảng foods), label khớp đúng mã AI trả về.

Go đổi label AI trả về thành món ăn; label chưa có trong DB thì dự đoán đó bị bỏ qua.
Chạy lại không tạo trùng (món đã có label thì bỏ qua).
Ảnh mỗi món là ảnh tạm (ô màu + tên không dấu), thay ảnh thật sau trên web admin.

Chạy (backend Go đang chạy, đã cấu hình R2 hoặc UPLOAD_DIR):
  python seed_foods.py --email <ADMIN_EMAIL>          # hỏi mật khẩu khi chạy
  (hoặc đặt biến môi trường PBL4_ADMIN_PASSWORD trước khi chạy)
"""
import argparse
import getpass
import json
import os

import cv2
import numpy as np
import requests

import config
from demo_web import VI_NAMES
from labels_map import to_dish_code


def placeholder(i, text):
    """Ảnh JPEG tạm: nền màu theo thứ tự món, tên món ở giữa (OpenCV không vẽ được chữ có dấu)."""
    hsv = np.full((480, 640, 3), (i * 6 % 180, 90, 210), np.uint8)
    img = cv2.cvtColor(hsv, cv2.COLOR_HSV2BGR)
    (w, h), _ = cv2.getTextSize(text, cv2.FONT_HERSHEY_SIMPLEX, 1.4, 3)
    cv2.putText(img, text, ((640 - w) // 2, (480 + h) // 2), cv2.FONT_HERSHEY_SIMPLEX, 1.4, (40, 40, 40), 3)
    return cv2.imencode(".jpg", img)[1].tobytes()


def existing_labels(api, headers):
    labels, page = set(), 1
    while True:
        r = requests.get(f"{api}/foods", params={"page": page, "size": 30}, headers=headers, timeout=10)
        r.raise_for_status()
        data = r.json()
        labels |= {f["label"] for f in data["items"]}
        if page * data["size"] >= data["total"]:
            return labels
        page += 1


def main():
    ap = argparse.ArgumentParser(description="Nhập 30 món của model vào backend Go")
    ap.add_argument("--email", required=True, help="ADMIN_EMAIL trong Server/.env")
    ap.add_argument("--go-url", default=config.GO_URL)
    args = ap.parse_args()
    password = os.environ.get("PBL4_ADMIN_PASSWORD") or getpass.getpass("Mật khẩu admin: ")
    api = args.go_url.rstrip("/") + "/api/v1"

    r = requests.post(f"{api}/auth/login", json={"email": args.email, "password": password}, timeout=10)
    if r.status_code != 200:
        raise SystemExit(f"Đăng nhập lỗi {r.status_code}: {r.text}")
    headers = {"Authorization": f"Bearer {r.json()['access_token']}"}

    sizes = [s["code"] for s in requests.get(f"{api}/sizes", timeout=10).json()]
    have = existing_labels(api, headers)
    classes = json.loads((config.MODEL_DIR / "labels.json").read_text(encoding="utf-8"))
    created = 0
    for c in classes:
        label, code = c["label"], to_dish_code(c["label"])
        if code in have:
            print(f"  đã có  {code}")
            continue
        up = requests.post(f"{api}/uploads", headers=headers, timeout=30,
                           files={"image": (f"{code}.jpg", placeholder(c["index"], label), "image/jpeg")})
        if up.status_code != 201:
            raise SystemExit(f"Tải ảnh lỗi {up.status_code}: {up.text} (đã cấu hình R2 hoặc UPLOAD_DIR chưa?)")
        name = VI_NAMES.get(label, label)
        body = {
            "name": name, "label": code, "sizes": sizes, "image_urls": [up.json()["url"]],
            "search_key": list(dict.fromkeys([name.lower(), label.lower()])),
        }
        r = requests.post(f"{api}/admin/foods", headers=headers, json=body, timeout=10)
        if r.status_code != 201:
            raise SystemExit(f"Tạo món {code} lỗi {r.status_code}: {r.text}")
        created += 1
        print(f"  tạo    {code:<18} {name}")
    print(f"Xong: tạo {created} món, {len(classes) - created} món đã có sẵn.")


if __name__ == "__main__":
    main()
