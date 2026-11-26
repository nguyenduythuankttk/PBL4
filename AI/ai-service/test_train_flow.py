"""Kiểm 1 lượt train trọn vẹn bằng dữ liệu giả, không cần model / onnx / onnxruntime: python test_train_flow.py

- Thứ tự lỗi: chưa món nào đủ ảnh -> báo thiếu ảnh (kể cả khi thiếu base_features); có món đủ ảnh mà thiếu
  base_features.npz -> câu lỗi tiếng Việt cho admin (thiếu đặc trưng 30 món gốc).
- K3 (giao việc phần 2): thêm 1 món mới bằng dữ liệu giả -> v2; activate v1 -> chỉ còn món gốc, model_version = 1.
- Đọc / ghi file đồng thời nhiều luồng trên Windows không lỗi (lỗi test_jobs lúc đạt lúc trượt 26/11).
"""
import json
import tempfile
import threading
from pathlib import Path

import cv2
import numpy as np

import config
import train_flow
from classifier import Classifier
from model_store import ModelStore, read_json, write_json
from sample_store import SampleStore
from train_flow import THIEU_BASE, JobFailed

D = 16
GOC = ["Banh beo", "Bun bo Hue", "Pho"]  # 3 "món gốc" thay cho 30 món


class Cfg:  # config thật, chỉ hạ số ảnh tối thiểu cho dữ liệu giả nhỏ
    pass


for k in dir(config):
    if k.isupper():
        setattr(Cfg, k, getattr(config, k))
Cfg.MIN_ANH, Cfg.MIN_NHOM, Cfg.MIN_VAL, Cfg.MIN_TEST, Cfg.MIN_NHOM_TRAIN = 20, 5, 4, 4, 3


class FakeSession:
    """Backbone giả: "ảnh" đầu vào đã là đặc trưng."""
    def __init__(self, path):
        pass

    def get_inputs(self):
        return [type("I", (), {"name": "input"})()]

    def run(self, _, feed):
        return [feed["input"]]


def featurize(bgrs):
    """Đặc trưng giả của ảnh: màu trung bình 4×4 ô (16 số, chỉ dùng kênh xanh lá), cùng thang với base giả."""
    return np.array([cv2.resize(b[:, :, 1], (4, 4), interpolation=cv2.INTER_AREA).astype(np.float32).ravel() / 25
                     for b in bgrs], np.float32)


def anh(rng, k):
    """Ảnh món mới: kênh xanh lá là 4×4 ô màu ngẫu nhiên phóng to (mỗi ảnh khác hẳn nhau, không gần trùng);
    đặc trưng trải đều 16 số, khác các cụm món gốc (mỗi cụm chỉ sáng 5 số)."""
    img = np.zeros((64, 64, 3), np.uint8)
    img[:, :, 1] = cv2.resize(rng.integers(60, 255, (4, 4), dtype=np.uint8), (64, 64), interpolation=cv2.INTER_NEAREST)
    return cv2.imencode(".png", img)[1].tobytes()


def setup(tmp):
    """model/ (v1 3 món gốc) + kho + classifier + base giả (cụm quanh từng hàng W)."""
    rng = np.random.default_rng(0)
    centers = np.zeros((3, D), np.float32)
    for k in range(3):
        centers[k, k * 5:(k + 1) * 5] = 4.0
    md = Path(tmp) / "model"
    md.mkdir()
    (md / "labels.json").write_text(json.dumps([{"index": i, "label": n} for i, n in enumerate(GOC)]), encoding="utf-8")
    (md / "backbone.onnx").write_bytes(b"gia")
    np.savez(md / "head.npz", W=centers, b=np.zeros(3, np.float32))
    models = ModelStore(Path(tmp) / "data")
    clf = Classifier(md, models, threshold=0.6, session_factory=FakeSession)

    def cum(n):
        X = np.concatenate([np.maximum(0, c + rng.normal(0, 0.3, (n, D))) for c in centers]).astype(np.float16)
        return X, np.repeat(np.arange(3), n).astype(np.int16)
    Xt, yt = cum(30)
    Xv, yv = cum(12)
    base = Path(tmp) / "data" / "base" / "base_features.npz"
    return clf, models, base, (Xt, yt, Xv, yv), rng


def ghi_base(base, arrays, labels=GOC):
    Xt, yt, Xv, yv = arrays
    base.parent.mkdir(parents=True, exist_ok=True)
    np.savez(base, X_train=Xt, y_train=yt, X_val=Xv, y_val=yv, labels=np.array(labels))


if __name__ == "__main__":
    with tempfile.TemporaryDirectory() as tmp:
        clf, models, base, arrays, rng = setup(tmp)
        samples = SampleStore(Path(tmp) / "data", Cfg, featurize)

        def activate(v, reason):
            clf.reload(v)
            models.set_current(v, reason)

        def chay(job_id, foods):
            return train_flow.run(job_id, foods, clf, models, samples, base, Cfg, activate, log=lambda s: None)

        foods = [{"food_id": 31, "label": "tau_hu"}]

        # 1) chưa có ảnh nào, cũng chưa có base_features -> báo thiếu ẢNH (không phải thiếu base)
        try:
            chay(1, foods)
            raise AssertionError("phải lỗi")
        except JobFailed as e:
            assert str(e).startswith("Không có món nào đủ ảnh để train"), e

        # 2) có ảnh nhưng chưa đủ (5 ảnh, 1 nhóm), thiếu base -> vẫn báo thiếu ảnh, kèm skipped
        samples.add(31, [anh(rng, i) for i in range(5)], group="video-0", source="video", label="tau_hu")
        try:
            chay(2, foods)
            raise AssertionError("phải lỗi")
        except JobFailed as e:
            assert str(e).startswith("Không có món nào đủ ảnh để train") and "cần ≥ 20" in str(e), e
            assert e.skipped and e.skipped[0]["food_id"] == 31 and e.skipped[0]["images"] == 5, e.skipped
            assert "(tau_hu: " in str(e), e  # Go không gửi "name" -> dùng mã món như cũ
        # 2b) Go gửi kèm "name" (tên tiếng Việt từ foods.name) -> câu lỗi dùng tên đó
        try:
            chay(2, [{"food_id": 31, "label": "tau_hu", "name": "Tàu hũ"}])
            raise AssertionError("phải lỗi")
        except JobFailed as e:
            assert "(Tàu hũ: " in str(e) and "tau_hu" not in str(e), e

        # 3) đủ ảnh (5 nhóm), THIẾU base_features -> câu lỗi rõ cho admin, version giữ nguyên
        for g in range(1, 5):
            samples.add(31, [anh(rng, 10 * g + i) for i in range(6)], group=f"video-{g}", source="video")
        assert samples.ready(31)[0], samples.ready(31)
        try:
            chay(3, foods)
            raise AssertionError("phải lỗi")
        except JobFailed as e:
            assert str(e) == THIEU_BASE and "base_features.npz" in str(e), e
        assert clf.version == 1 and models.version_numbers() == [1]

        # 4) base không khớp 30 món gốc -> lỗi, không train
        ghi_base(base, arrays, labels=["Banh beo", "Bun bo Hue", "Mon la"])
        try:
            chay(4, foods)
            raise AssertionError("phải lỗi")
        except JobFailed as e:
            assert "không khớp" in str(e), e

        # 5) K3: đủ ảnh + base đúng -> v2 có món mới, kích hoạt; rollback v1 -> chỉ còn món gốc
        ghi_base(base, arrays)
        out = chay(5, foods)
        assert out["version"] == 2 and clf.version == 2, out
        assert out["metrics"]["foods"][0]["label"] == "tau_hu" and out["metrics"]["foods"][0]["food_id"] == 31, out
        assert clf.labels == ["banh_beo", "bun_bo_hue", "pho", "tau_hu"], clf.labels
        x_moi = featurize([cv2.imdecode(np.frombuffer(anh(rng, 99), np.uint8), cv2.IMREAD_COLOR)])
        assert clf.predict(x_moi, 1)[0][0] == "tau_hu", clf.predict(x_moi, 3)
        man = models.info(2)["manifest"]
        assert man["source"] == "system" and man["job_id"] == 5 and man["parent"] == 1 and "31" in man["samples"]
        assert all(r["split"] for r in samples.index(31)), "tập ảnh đã dùng phải được khoá"
        activate(1, "rollback")
        assert clf.version == 1 and clf.threshold == 0.6 and "tau_hu" not in clf.labels
        assert clf.predict(x_moi, 1)[0][0] in ("banh_beo", "bun_bo_hue", "pho")
        activate(2, "bật lại")
        assert clf.version == 2

        # 6) đọc / ghi cùng 1 file JSON từ nhiều luồng (Windows: os.replace đè lúc luồng khác đang mở đọc)
        p = Path(tmp) / "data" / "tranh_chap.json"
        write_json(p, {"n": 0})
        loi = []

        def ghi():
            for i in range(150):
                try:
                    write_json(p, {"n": i})
                except Exception as e:  # noqa: BLE001
                    loi.append(e)

        def doc():
            for _ in range(300):
                try:
                    read_json(p)
                except Exception as e:  # noqa: BLE001
                    loi.append(e)

        ts = [threading.Thread(target=f) for f in (ghi, ghi, doc, doc, doc)]
        for t in ts:
            t.start()
        for t in ts:
            t.join()
        assert not loi, loi[:3]
        assert not list(p.parent.glob(".tranh_chap*")), "còn file tạm sót lại"
    print("test_train_flow: đạt (thứ tự lỗi, thiếu base_features, K3 rollback, đọc / ghi đồng thời)")
