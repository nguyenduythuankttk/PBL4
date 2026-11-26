"""Bảng ngưỡng của version đang chạy trên VAL 30 món gốc, so với bảng cũ model/threshold_table.csv.

  python AI/tools/kiem_nguong.py              (cần <AI_DATA_DIR>/base/base_features.npz tải từ Kaggle)
  python AI/tools/kiem_nguong.py --ghi        ghi bảng + top-1 val vào metrics.json của version đang chạy (giữ ngưỡng cũ)

Bảng cũ do notebook 03-tune-resnet50-and-export tính trên TEST (5.040 ảnh); bảng này tính trên VAL (2.515 ảnh)
-> lệch vài điểm là bình thường. Mỗi version từ nay chỉ dùng val (test để dành cho báo cáo).
"""
import argparse
import csv
import json
import sys
from pathlib import Path

import numpy as np

SERVICE = Path(__file__).resolve().parent.parent / "ai-service"
sys.path.insert(0, str(SERVICE))

import config  # noqa: E402
from classifier import softmax  # noqa: E402
from console import use_utf8_output  # noqa: E402
from model_store import ModelStore, write_json  # noqa: E402
from nguong import bang_nguong, chon_nguong  # noqa: E402


def main():
    use_utf8_output()
    ap = argparse.ArgumentParser(description="Bảng ngưỡng của version đang chạy trên val 30 món gốc")
    ap.add_argument("--base", default=str(config.AI_DATA_DIR / "base" / "base_features.npz"))
    ap.add_argument("--ghi", action="store_true", help="ghi bảng vào metrics.json của version đang chạy")
    args = ap.parse_args()
    if not Path(args.base).is_file():
        sys.exit(f"thiếu {args.base}: chạy AI/tools/build_base_features.py trên Kaggle rồi tải về (báo cáo M1 mục 3)")

    store = ModelStore(config.AI_DATA_DIR)
    v = store.current()
    if v is None:
        sys.exit("chưa có version nào: chạy server.py 1 lần để tạo v1")
    _, W, b, labels, threshold, _ = store.load(v)
    with np.load(args.base) as z:
        X, y_idx, base_labels = z["X_val"].astype(np.float32), z["y_val"], list(z["labels"])
    from labels_map import to_dish_code
    codes = [to_dish_code(x) for x in base_labels]
    idx = {m: i for i, m in enumerate(labels)}
    y = np.array([idx[codes[k]] for k in y_idx])  # chỉ số theo nhãn của version (version sau có thêm món)
    probs = softmax((X @ W.T + b).astype(np.float64))
    top1 = float((probs.argmax(1) == y).mean())
    bang = bang_nguong(probs, y, config.NGUONG_BUOC)
    chon = chon_nguong(bang, config.NGUONG_MUC_TIEU, config.NGUONG_MIN, config.NGUONG_MAX)

    cu = {}
    old = config.MODEL_DIR / "threshold_table.csv"
    if old.is_file():
        with open(old, encoding="utf-8") as f:
            cu = {round(float(r["threshold"]), 2): r for r in csv.DictReader(f)}
    print(f"Version {v}: top-1 val 30 món gốc = {top1:.2%} trên {len(y)} ảnh (rn50_strong đo trên Kaggle: 87,28%)")
    print(f"{'ngưỡng':>7} | {'giữ lại (val)':>13} | {'đúng (val)':>10} | {'giữ lại (test cũ)':>17} | {'đúng (test cũ)':>14}")
    for r in bang:
        o = cu.get(round(r["t"], 2))
        old_cov = f"{float(o['coverage']):.1f}%" if o else "-"
        old_acc = f"{float(o['acc_kept']):.2f}%" if o else "-"
        mark = "  <- đang dùng" if abs(r["t"] - threshold) < 1e-9 else f"  <- tự chọn (đúng >= {config.NGUONG_MUC_TIEU:.1%})" if abs(r["t"] - chon) < 1e-9 else ""
        print(f"{r['t']:>7.2f} | {r['coverage']:>12.1%} | {r['acc_kept']:>9.2%} | {old_cov:>17} | {old_acc:>14}{mark}")
    print(f"Ngưỡng tự chọn theo quy tắc mới: {chon:g} (version {v} vẫn dùng {threshold:g} tới khi train version mới)")

    if args.ghi:
        d = store.vdir(v)
        m = json.loads((d / "metrics.json").read_text(encoding="utf-8"))
        m.update({"val_top1_local": top1, "threshold_table": bang, "threshold_suggested": chon, "val_images": int(len(y))})
        write_json(d / "metrics.json", m)
        print(f"Đã ghi vào {d / 'metrics.json'}")


if __name__ == "__main__":
    main()
