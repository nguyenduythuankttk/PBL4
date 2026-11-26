"""Chạy 1 lần: tách model/food30.onnx thành model/backbone.onnx + model/head.npz, rồi KIỂM kết quả.

  pip install -r AI/tools/requirements.txt
  python AI/tools/tach_model.py --images <thư mục ảnh> [--images <thư mục khác>]

Kiểm (bắt buộc trước khi dùng): trên >= 20 ảnh, so softmax(backbone(x)·Wᵀ + b) với food30.onnx nguyên khối:
  - sai số xác suất lớn nhất <= 1e-4
  - top-5 giống hệt từng ảnh
Đo thêm thời gian backbone / ảnh trên CPU máy này. Không đạt -> mã thoát 1, KHÔNG dùng file vừa tách.
Sau khi tách, service tự tạo v1 trong <AI_DATA_DIR>/models/ lần chạy đầu (model_store.py).
"""
import argparse
import json
import sys
import time
from pathlib import Path

import cv2
import numpy as np

SERVICE = Path(__file__).resolve().parent.parent / "ai-service"
sys.path.insert(0, str(SERVICE))

from classifier import softmax  # noqa: E402
from model_split import tach  # noqa: E402
from preprocess import Preprocessor  # noqa: E402

IMAGE_EXT = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}


def list_images(folders, limit):
    files = []
    for f in folders:
        files += sorted(p for p in Path(f).rglob("*") if p.suffix.lower() in IMAGE_EXT)
    return files[:limit]


def read_bgr(path):
    # cv2.imread không đọc được đường dẫn có dấu tiếng Việt trên Windows -> đọc bytes rồi imdecode
    data = np.fromfile(str(path), np.uint8)
    img = cv2.imdecode(data, cv2.IMREAD_COLOR)
    if img is None:
        raise ValueError(f"không đọc được ảnh {path}")
    return img


def main():
    ap = argparse.ArgumentParser(description="Tách food30.onnx thành backbone + lớp cuối và kiểm")
    ap.add_argument("--model-dir", default=str(SERVICE / "model"))
    ap.add_argument("--images", action="append", required=True, help="thư mục ảnh để kiểm (lặp lại được)")
    ap.add_argument("--max-images", type=int, default=60)
    ap.add_argument("--report", help="ghi kết quả kiểm ra file JSON")
    args = ap.parse_args()
    import onnxruntime as ort

    model_dir = Path(args.model_dir)
    backbone_path, head_path, feat = tach(model_dir / "food30.onnx", model_dir)
    print(f"Đã tách: {backbone_path.name} (cắt tại '{feat}'), {head_path.name}")

    full = ort.InferenceSession(str(model_dir / "food30.onnx"), providers=["CPUExecutionProvider"])
    back = ort.InferenceSession(str(backbone_path), providers=["CPUExecutionProvider"])
    with np.load(head_path) as h:
        W, b = h["W"], h["b"]
    prep = Preprocessor(model_dir / "preprocess.json")

    files = list_images(args.images, args.max_images)
    if len(files) < 20:
        sys.exit(f"cần >= 20 ảnh để kiểm, mới có {len(files)}")
    max_diff, same_top5, times = 0.0, 0, []
    for p in files:
        x = prep(read_bgr(p))
        p_full = softmax(full.run(None, {full.get_inputs()[0].name: x})[0].astype(np.float64))[0]
        t0 = time.perf_counter()
        f = back.run(None, {back.get_inputs()[0].name: x})[0]
        times.append((time.perf_counter() - t0) * 1000)
        assert f.shape == (1, W.shape[1]), f"đặc trưng có dạng {f.shape}, cần (1, {W.shape[1]})"
        p_split = softmax((f @ W.T + b).astype(np.float64))[0]
        max_diff = max(max_diff, float(np.abs(p_full - p_split).max()))
        same_top5 += list(p_full.argsort()[::-1][:5]) == list(p_split.argsort()[::-1][:5])

    ms = float(np.median(times[1:] if len(times) > 1 else times))  # bỏ lượt đầu (khởi động)
    result = {
        "images": len(files), "max_abs_diff_prob": max_diff, "top5_identical": same_top5,
        "backbone_ms_per_image_median": round(ms, 1), "feature_dim": int(W.shape[1]), "classes": int(W.shape[0]),
    }
    ok = max_diff <= 1e-4 and same_top5 == len(files)
    print(json.dumps(result, ensure_ascii=False, indent=2))
    print("ĐẠT" if ok else "KHÔNG ĐẠT: không dùng file vừa tách")
    if args.report:
        Path(args.report).write_text(json.dumps({**result, "ok": ok}, ensure_ascii=False, indent=2), encoding="utf-8")
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
