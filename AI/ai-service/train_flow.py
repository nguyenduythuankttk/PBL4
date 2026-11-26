"""Một lượt train (dùng chung cho mọi cách; cách A = mode "head" gọi train_head.fit).

Thứ tự:
  1. Món trong yêu cầu /train có ảnh trong kho mà chưa đủ (>= 100 ảnh, >= 5 nhóm, val / test >= 20) -> "skipped".
  2. Ghép dữ liệu: đặc trưng 30 món gốc (base_features.npz, train + val) + món mới (train có bản tăng cường, val bản gốc).
     Tập test của món mới KHÔNG dùng ở đây (để dành cho số liệu báo cáo).
  3. Train -> xác suất val của model mới; model đang chạy chấm CÙNG tập val.
  4. Cổng G1–G4 (danh_gia.py) + bảng ngưỡng mới.
  5. Đạt -> ghi version mới (backbone giữ nguyên) -> khoá tập ảnh đã dùng -> kích hoạt + nạp nóng.
     Không đạt -> lỗi kèm câu giải thích, version đang chạy giữ nguyên.
"""
from pathlib import Path

import numpy as np

import train_head
from danh_gia import danh_gia
from labels_map import to_dish_code
from model_store import sha256_12


class JobFailed(Exception):
    """Lượt train không đạt / không chạy được. str(e) là câu cho admin (Go trả nguyên vào "error")."""

    def __init__(self, message, skipped=None, metrics=None):
        super().__init__(message)
        self.skipped = skipped or []
        self.metrics = metrics


THIEU_BASE = ("Chưa train được: máy chủ AI thiếu dữ liệu đặc trưng của 30 món gốc (file base_features.npz). "
              "Người kỹ thuật cần tải file này từ GitHub Releases rồi đặt vào thư mục base/ của AI, sau đó bấm Train lại.")


def doc_base(path, skipped=None):
    """base_features.npz -> dict X_train, y_train (mã món), X_val, y_val (mã món), codes (30 mã gốc theo index)."""
    if not Path(path).is_file():
        raise JobFailed(THIEU_BASE, skipped)
    with np.load(path) as z:
        codes = [to_dish_code(x) for x in z["labels"]]
        c = np.array(codes)
        return {"X_train": z["X_train"].astype(np.float32), "y_train": c[z["y_train"]],
                "X_val": z["X_val"].astype(np.float32), "y_val": c[z["y_val"]], "codes": codes}


def run(job_id, foods, clf, models, samples, base_path, cfg, activate, use_aug=True, log=print, fit=train_head.fit):
    """foods: [{"food_id", "label", "name"?}] (mọi món Go đang có). Trả {"version", "skipped", "metrics"}; lỗi -> JobFailed.

    "name" (tên tiếng Việt Go lấy từ foods.name) chỉ dùng cho câu lỗi gửi admin; thiếu thì dùng mã món như cũ.
    """
    v_cur = clf.version
    names = {}  # mã món -> tên tiếng Việt cho câu lỗi
    for f in foods:
        code, name = to_dish_code(str(f.get("label") or "")), str(f.get("name") or "").strip()
        if code and name:
            names[code] = name
    _, W0, b0, labels0, _, manifest0 = models.load(v_cur)
    # 30 món gốc = nhãn không có food_id của bản gốc nhà máy (v1); không cần đọc base_features ở bước này
    goc = {x["label"] for x in models.info(1 if models.exists(1) else v_cur)["labels"] if x.get("food_id") is None}

    # 1. món có ảnh: đủ thì vào lượt, chưa đủ thì skipped (kiểm TRƯỚC khi đọc base_features: thiếu ảnh thì báo thiếu ảnh)
    food_of = {}           # mã món -> food_id (món admin thêm)
    use, skipped = [], []
    for f in foods:
        fid, label = int(f["food_id"]), to_dish_code(str(f.get("label") or ""))
        if not samples.index(fid):
            continue
        if not label:
            label = samples.label(fid) or ""
        ok, ly_do, st = samples.ready(fid)
        if not ok:
            skipped.append({"food_id": fid, "label": label, "images": st["images"], "groups": st["groups"], "reason": ly_do})
            continue
        if label in goc:
            skipped.append({"food_id": fid, "label": label, "images": st["images"], "groups": st["groups"],
                            "reason": "mã món trùng 1 trong 30 món gốc (thêm ảnh cho món gốc để sau)"})
            continue
        food_of[label] = fid
        use.append((fid, label))
    # món đã thêm ở version trước vẫn giữ (không bỏ nhãn), kể cả khi lượt này không có trong danh sách
    labels = list(labels0) + [lb for _, lb in use if lb not in labels0]
    for lb in labels:
        if lb not in goc and lb not in food_of:
            fid = next((x.get("food_id") for x in models.info(v_cur)["labels"] if x["label"] == lb), None)
            if fid is not None and samples.index(fid):
                food_of[lb] = int(fid)
    idx = {lb: i for i, lb in enumerate(labels)}
    if not food_of:
        ly_do = "; ".join(f"{names.get(s['label']) or s['label'] or s['food_id']}: {s['reason']}" for s in skipped)
        raise JobFailed("Không có món nào đủ ảnh để train" + (f" ({ly_do})." if ly_do else ": chưa thêm ảnh cho món nào."), skipped)
    base = doc_base(base_path, skipped)  # có món đủ ảnh rồi mới cần đặc trưng 30 món gốc
    if set(base["codes"]) != goc:
        raise JobFailed("Dữ liệu đặc trưng 30 món gốc (base_features.npz) không khớp danh sách món của model gốc: "
                        "tải lại đúng file trên GitHub Releases.", skipped)

    # 2. ghép dữ liệu
    Xs, ys, Xv, yv = [base["X_train"]], [base["y_train"]], [base["X_val"]], [base["y_val"]]
    used = {}
    for lb, fid in food_of.items():
        ds = samples.dataset(fid, use_aug=use_aug)
        if not len(ds["train"]) or not len(ds["val"]):
            raise JobFailed(f"{names.get(lb, lb)}: không có ảnh train / val sau khi chia tập (món {fid})", skipped)
        Xs.append(ds["train"])
        ys.append(np.array([lb] * len(ds["train"])))
        Xv.append(ds["val"])
        yv.append(np.array([lb] * len(ds["val"])))
        used[fid] = samples.split(fid)
    X, y_code = np.concatenate(Xs), np.concatenate(ys)
    X_val, yv_code = np.concatenate(Xv), np.concatenate(yv)
    y = np.array([idx[c] for c in y_code])
    y_val = np.array([idx[c] for c in yv_code])
    log(f"[train {job_id}] {len(labels)} món ({len(labels) - len(labels0)} món mới), {len(y)} ảnh train, {len(y_val)} ảnh val")

    # 3. train + chấm
    W, b, info = fit(X, y, X_val, y_val, W0, b0, len(labels), cfg, log=lambda s: log(f"[train {job_id}] {s}"))
    p_old = train_head.softmax(X_val @ W0.T + b0)
    p_new = train_head.softmax(X_val @ W.T + b)

    # 4. cổng
    g = danh_gia(p_old, labels0, p_new, labels, yv_code, base["codes"], cfg, names=names)
    foods_metrics = [{"food_id": food_of.get(f["label"]), "label": f["label"], "top1": f["top1"], "test_images": f["n"]}
                     for f in g["foods"]]
    metrics = {"base_top1": g["base_top1_moi"], "base_top1_before": g["base_top1_cu"], "foods": foods_metrics,
               "threshold": g["threshold"], "threshold_table": g["threshold_table"], "gate": g["checks"],
               "old_foods": g["cu"][:10], "train": info}
    if not g["pass"]:
        raise JobFailed(" ".join(g["messages"]) or "Không qua cổng kiểm định.", skipped, metrics)

    # 5. ghi version + kích hoạt
    fid_of = {x["label"]: x.get("food_id") for x in models.info(v_cur)["labels"]}
    fid_of.update(food_of)
    labels_json = [{"index": i, "label": lb, "food_id": fid_of.get(lb)} for i, lb in enumerate(labels)]
    manifest = {
        "backbone": manifest0["backbone"], "source": "system", "job_id": job_id, "parent": v_cur,
        "base_features": sha256_12(base_path),
        "samples": {str(fid): {s: sorted(r["sha1"] for r in samples.index(fid) if sp.get(r["group"]) == s)
                               for s in ("train", "val", "test")} for fid, sp in used.items()},
        "params": {"mode": "head", "augment": use_aug, **{k: info[k] for k in ("lr", "l2", "max_iter", "early_stop", "init")}},
    }
    v = models.new_version(W, b, labels_json, {**metrics, "val_top1": g["base_top1_moi"]}, manifest)
    for fid, sp in used.items():
        samples.khoa_tap(fid, sp)
    activate(v, f"lượt train {job_id} (cách A) đạt cổng kiểm định")
    log(f"[train {job_id}] xong: version {v}, top-1 val 30 món {g['base_top1_moi']:.2%}, ngưỡng {g['threshold']:g}")
    return {"version": v, "skipped": skipped, "metrics": {"base_top1": g["base_top1_moi"], "foods": foods_metrics}}
