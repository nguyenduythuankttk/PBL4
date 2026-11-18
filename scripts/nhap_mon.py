#!/usr/bin/env python3
"""Nhập món từ i18n/foods.tsv + i18n/foods_meta.tsv vào server (POST /api/v1/admin/foods/import),
rồi kiểm DB có đúng các mã món trong foods_meta.tsv (30 món, banh_beo ... xoi_xeo).

    export PBL4_ADMIN_TOKEN=$(cd Server && go run ./cmd/devtoken)   # token admin 24 giờ, không in ra màn hình
    python3 scripts/nhap_mon.py [--api http://localhost:8080] [--chi-kiem]

- Chạy lại nhiều lần không nhân bản: server upsert theo label, lần 2 trở đi món không đổi ra "giữ nguyên".
- Không xoá món nào: món thừa / thiếu / trùng mã chỉ in ra để người dùng xử lý.
- Mã thoát 1 khi nhập lỗi hoặc DB lệch danh sách. Chỉ dùng thư viện chuẩn (như i18n_build.py).
"""
import argparse
import json
import os
import sys
import urllib.error
import urllib.request

from i18n_build import FOODS_JSON, foods_files, read_tsv


def call(api, method, path, token=None, body=None):
    headers = {"Content-Type": "application/json", "Accept-Language": "vi"}
    if token:
        headers["Authorization"] = "Bearer " + token
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    req = urllib.request.Request(api.rstrip("/") + "/api/v1" + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            return r.status, json.load(r)
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"{}")
    except urllib.error.URLError as e:
        sys.exit(f"Không gọi được {api}: {e.reason}")


def labels_in_db(api):
    labels, page = [], 1
    while True:
        code, res = call(api, "GET", f"/foods?page={page}&size=30")
        if code != 200:
            sys.exit(f"GET /foods lỗi {code}: {res}")
        labels += [f["label"] for f in res["items"]]
        if not res["items"] or len(labels) >= res["total"]:
            return labels
        page += 1


def main():
    sys.stdout.reconfigure(encoding="utf-8")  # console Windows (cp1252), như i18n_build.py
    sys.stderr.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description="Nhập món từ i18n/*.tsv vào server và kiểm đủ món")
    ap.add_argument("--api", default=os.environ.get("PBL4_API_URL", "http://localhost:8080"))
    ap.add_argument("--chi-kiem", action="store_true", help="không nhập, chỉ so mã món trong DB với foods_meta.tsv")
    args = ap.parse_args()

    meta = read_tsv("foods_meta.tsv")
    want = [m["label"] for m in meta]
    ok = True
    if not args.chi_kiem:
        token = os.environ.get("PBL4_ADMIN_TOKEN")
        if not token:
            sys.exit("Chưa đặt PBL4_ADMIN_TOKEN (token admin, xem đầu file scripts/nhap_mon.py)")
        items = json.loads(foods_files(read_tsv("foods.tsv"), meta)[FOODS_JSON])
        code, res = call(args.api, "POST", "/admin/foods/import", token, items)
        if code != 200:  # sai 1 món: server trả món đó (index, label), không ghi gì
            sys.exit(f"Nhập lỗi {code}: {json.dumps(res, ensure_ascii=False)}")
        print(f"Nhập {len(items)} món: tạo mới {res['created']}, cập nhật {res['updated']}, giữ nguyên {res['skipped']}")
        for e in res.get("errors") or []:
            print(f"  chú ý: {e.get('label')}: {e.get('error')}")

    have = labels_in_db(args.api)
    missing = sorted(set(want) - set(have))
    extra = sorted(set(have) - set(want))
    dup = sorted({x for x in have if have.count(x) > 1})
    print(f"DB có {len(have)} món, danh sách cần {len(want)} món.")
    for title, labels in (("Thiếu (có trong foods_meta.tsv, không có trong DB)", missing),
                          ("Thừa (có trong DB, không có trong foods_meta.tsv)", extra),
                          ("Trùng mã", dup)):
        if labels:
            ok = False
            print(f"{title}: {', '.join(labels)}")
    print("Đủ, đúng mã." if ok else "Lệch: xem danh sách trên, không tự xoá món.")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
