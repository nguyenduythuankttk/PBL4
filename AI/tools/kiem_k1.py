"""K1 (giao việc phần 2): train lại lớp cuối CHỈ với 30 món gốc -> top-1 val phải ≈ 87,28% (lệch <= 0,5 điểm).
Đạt = code train (train_head.py) đúng. Đo luôn thời gian 1 lượt trên máy này.

  python AI/tools/kiem_k1.py                 (cần <AI_DATA_DIR>/base/base_features.npz tải từ Kaggle)

2 cách chạy, in cả 2:
  A) bắt đầu từ W, b của v1 (giống lượt train thật: hàng món cũ = version đang chạy)
  B) bắt đầu từ W = 0, b = 0 (học lại lớp cuối TỪ ĐẦU): đạt ≈ 87% mới chứng minh thuật toán tự tìm ra lớp cuối tốt
Không ghi gì vào kho model.
"""
import argparse
import sys
import time
from pathlib import Path

import numpy as np

SERVICE = Path(__file__).resolve().parent.parent / "ai-service"
sys.path.insert(0, str(SERVICE))

import config  # noqa: E402
import train_head  # noqa: E402
from console import use_utf8_output  # noqa: E402
from model_store import ModelStore  # noqa: E402

MUC = 0.8728


def main():
    use_utf8_output()
    ap = argparse.ArgumentParser(description="K1: train lại chỉ 30 món gốc")
    ap.add_argument("--base", default=str(config.AI_DATA_DIR / "base" / "base_features.npz"))
    # cách B: thử 26/11 trên base_features thật -> lr 1e-3 + L2 1e-3 tốt nhất (86,80%); lr 1e-2 / 3e-3 dừng ở 86,68%
    ap.add_argument("--lr-tu-dau", type=float, default=1e-3, help="lr cho cách B")
    ap.add_argument("--l2-tu-dau", type=float, default=1e-3, help="phạt L2 cho cách B")
    ap.add_argument("--vong-tu-dau", type=int, default=1500)
    args = ap.parse_args()
    if not Path(args.base).is_file():
        sys.exit(f"thiếu {args.base}: chạy build_base_features.py trên Kaggle rồi tải về (báo cáo M1 mục 3)")

    store = ModelStore(config.AI_DATA_DIR)
    v1 = 1 if store.exists(1) else store.current()
    _, W0, b0, labels, _, _ = store.load(v1)
    t0 = time.time()
    with np.load(args.base) as z:
        X, y, Xv, yv = (z["X_train"].astype(np.float32), z["y_train"].astype(np.int64),
                        z["X_val"].astype(np.float32), z["y_val"].astype(np.int64))
    print(f"Đọc base_features: {len(y)} ảnh train, {len(yv)} ảnh val, {time.time() - t0:.1f} giây")
    print(f"v1 chưa train: top-1 val = {train_head.top1(W0, b0, Xv, yv):.2%} (mốc rn50_strong {MUC:.2%})")

    ket_qua = []
    W, b, info = train_head.fit(X, y, Xv, yv, W0, b0, len(labels), config, log=print)
    ket_qua.append(("A) từ v1", info))
    cfg_b = type("C", (), {"HEAD_LR": args.lr_tu_dau, "HEAD_L2": args.l2_tu_dau,
                           "HEAD_SO_VONG": args.vong_tu_dau, "HEAD_DUNG_SOM": config.HEAD_DUNG_SOM * 4})
    Wz = np.zeros((0, W0.shape[1]), np.float32)
    _, _, info_b = train_head.fit(X, y, Xv, yv, Wz, np.zeros(0, np.float32), len(labels), cfg_b, init="zero", log=print)
    ket_qua.append(("B) từ 0", info_b))

    print("\nKết quả K1:")
    ok_all = True
    for ten, i in ket_qua:
        lech = (i["val_top1"] - MUC) * 100
        ok = abs(lech) <= 0.5 or (ten.startswith("A") and lech > 0)
        ok_all &= ok
        print(f"  {ten:<9} top-1 val {i['val_top1']:.2%} (lệch {lech:+.2f} điểm), {i['iterations']} vòng "
              f"(tốt nhất ở vòng {i['best_iteration']}), {i['seconds']:.1f} giây -> {'ĐẠT' if ok else 'KHÔNG ĐẠT'}")
    print("K1 ĐẠT" if ok_all else "K1 KHÔNG ĐẠT: xem lại train_head.py / tiền xử lý base_features")


if __name__ == "__main__":
    main()
