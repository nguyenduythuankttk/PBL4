"""Đổi tên lớp gốc của model sang mã chuẩn dùng chung với backend Go.

Ví dụ: "Bun bo Hue" -> "bun_bo_hue". KHÔNG đổi tên lớp trong model (đổi là phải train lại).
Chạy `python labels_map.py` để in bảng mã đủ 30 món (gửi cho bạn backend).
"""
import re
import unicodedata


def to_dish_code(label):
    s = label.replace("đ", "d").replace("Đ", "D")
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode()
    return re.sub(r"[^a-z0-9]+", "_", s.lower()).strip("_")


if __name__ == "__main__":
    import json

    from config import MODEL_DIR

    for x in json.loads((MODEL_DIR / "labels.json").read_text(encoding="utf-8")):
        print(f'{x["index"]:>2}  {x["label"]:<18} -> {to_dish_code(x["label"])}')
