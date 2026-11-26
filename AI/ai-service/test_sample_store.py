"""Kiểm kho ảnh huấn luyện + chia tập theo nhóm, không cần model: python test_sample_store.py

Đặc trưng giả: ảnh thu về 16×16, trừ trung bình -> 2 ảnh gần giống nhau có cosine ~1, 2 ảnh ngẫu nhiên khác nhau ~0.
"""
import tempfile
from types import SimpleNamespace

import cv2
import numpy as np

import config
from sample_store import SampleStore, chia_tap, kiem_du


def featurize(bgrs):
    out = []
    for b in bgrs:
        v = cv2.resize(b, (16, 16), interpolation=cv2.INTER_AREA).astype(np.float32).ravel()
        out.append(v - v.mean())
    return np.array(out, np.float32)


def jpg(seed, size=(480, 640)):
    rng = np.random.default_rng(seed)
    img = cv2.resize(rng.integers(0, 255, (12, 16, 3), dtype=np.uint8), (size[1], size[0]), interpolation=cv2.INTER_CUBIC)
    return cv2.imencode(".jpg", img, [cv2.IMWRITE_JPEG_QUALITY, 95])[1].tobytes()


def gan_giong(data):
    """Cùng ảnh, sáng hơn 1 chút, nén lại chất lượng khác -> sha1 khác nhưng gần trùng."""
    img = cv2.imdecode(np.frombuffer(data, np.uint8), cv2.IMREAD_COLOR)
    return cv2.imencode(".jpg", cv2.convertScaleAbs(img, alpha=1.02, beta=3), [cv2.IMWRITE_JPEG_QUALITY, 80])[1].tobytes()


def lat(bgr, sha1):
    """Tăng cường giả: 2 bản (lật ngang, lật dọc)."""
    return [cv2.flip(bgr, 1), cv2.flip(bgr, 0)]


if __name__ == "__main__":
    # ---------- chia tập theo nhóm (hàm thuần) ----------
    cfg = SimpleNamespace(MIN_ANH=100, MIN_NHOM=5, MIN_VAL=20, MIN_TEST=20, MIN_NHOM_TRAIN=3)
    groups = {"video-1": (30, "video"), "video-2": (30, "video"), "video-3": (30, "video"),
              "video-4": (30, "video"), "kiosk-1": (25, "kiosk")}
    s1 = chia_tap(groups, cfg)
    assert s1["kiosk-1"] == "test", s1                          # kiosk ưu tiên vào test
    assert list(s1.values()).count("val") == 1 and list(s1.values()).count("train") == 3, s1
    assert chia_tap(groups, cfg) == s1                          # chạy lại ra y hệt (thứ tự theo hash)
    ok, ly_do, st = kiem_du(groups, s1, cfg)
    assert ok and st["images"] == 145 and st["test"]["images"] == 25, (ly_do, st)
    # thêm nhóm mới sau khi đã khoá tập: nhóm cũ giữ nguyên
    locked = dict(s1)
    s2 = chia_tap({**groups, "video-5": (30, "video")}, cfg, locked)
    assert all(s2[g] == s1[g] for g in s1) and s2["video-5"] == "train", s2
    # chưa đủ: lý do rõ ràng
    ok, ly_do, _ = kiem_du({"a": (40, "video")}, chia_tap({"a": (40, "video")}, cfg), cfg)
    assert not ok and "cần ≥ 100" in ly_do and "cần ≥ 5" in ly_do, ly_do
    small = {f"g{i}": (21, "video") for i in range(5)}
    ok, ly_do, st = kiem_du(small, chia_tap(small, cfg), cfg)
    assert ok and st["train"]["groups"] == 3, (ly_do, st)
    ok, ly_do, _ = kiem_du({f"g{i}": (25, "video") for i in range(4)} | {"lon": (5, "video")},
                           {"g0": "test", "g1": "val", "g2": "train", "g3": "train", "lon": "train"}, cfg)
    assert ok, ly_do

    # ---------- kho ảnh ----------
    with tempfile.TemporaryDirectory() as tmp:
        store = SampleStore(tmp, config, featurize)
        a = [jpg(i) for i in range(3)]
        r = store.add(31, a, label="tau_hu")
        assert (r["added"], r["duplicate"], r["near_duplicate"], r["count"], r["groups"]) == (3, 0, 0, 3, 3), r
        assert store.label(31) == "tau_hu"
        r = store.add(31, a)                                           # trùng hệt
        assert r["added"] == 0 and r["duplicate"] == 3, r
        r = store.add(31, [gan_giong(a[0]), b"khong phai anh"])        # gần trùng + hỏng
        assert r["added"] == 0 and r["near_duplicate"] == 1 and r["invalid"] == 1, r

        # 1 video = 1 nhóm, ảnh lưu cạnh ngắn 320px
        r = store.add(31, [jpg(100 + i) for i in range(25)], group="video-1", source="video", augment=lat)
        assert r["added"] == 25 and r["groups"] == 4, r
        rows = store.index(31)
        p = store.image_path(31, rows[-1]["sha1"])
        h, w = cv2.imread(str(p)).shape[:2]
        assert min(h, w) == 320, (h, w)
        assert store.image_path(31, "../../etc") is None

        # đặc trưng: bản gốc + 2 bản tăng cường cho ảnh video; GET /samples đúng hợp đồng, mới nhất trước
        sha, feat, aug = store.feats(31)
        assert len(sha) == 3 + 25 * 3 and feat.dtype == np.float16 and sorted(set(aug.tolist())) == [0, 1, 2]
        sm = store.summary(31)
        assert set(sm) == {"food_id", "count", "groups", "min_images", "min_groups", "samples"}
        assert sm["count"] == 28 and sm["groups"] == 4 and sm["samples"][0]["sha1"] == rows[-1]["sha1"]

        # dataset: val / test chỉ bản gốc, train có cả bản tăng cường
        split = store.split(31)
        ds = store.dataset(31)
        n_train_goc = sum(1 for r_ in rows if split[r_["group"]] == "train")
        aug_train = sum(1 for r_ in rows if split[r_["group"]] == "train" and r_["group"] == "video-1") * 2
        assert len(ds["train"]) == n_train_goc + aug_train, (len(ds["train"]), n_train_goc, aug_train)
        assert len(ds["val"]) + len(ds["test"]) + n_train_goc == 28
        assert len(store.dataset(31, use_aug=False)["train"]) == n_train_goc

        # khoá tập rồi thêm nhóm mới: nhóm cũ không đổi tập
        store.khoa_tap(31, split)
        store.add(31, [jpg(500 + i) for i in range(5)], group="video-2", source="video")
        split2 = store.split(31)
        assert all(split2[g] == split[g] for g in split), (split, split2)

        # xoá 1 ảnh: mất cả file, dòng index, đặc trưng gốc + tăng cường
        victim = [r_ for r_ in store.index(31) if r_["group"] == "video-1"][0]["sha1"]
        assert store.delete(31, victim) and not store.delete(31, victim)
        sha, _, _ = store.feats(31)
        assert victim not in set(sha.tolist()) and store.image_path(31, victim) is None
        assert store.summary(31)["count"] == 32

        # chưa có model 2 khúc: thêm ảnh báo lỗi rõ ràng
        try:
            SampleStore(tmp, config).add(31, a)
            raise AssertionError("phải lỗi")
        except RuntimeError as e:
            assert "tach_model" in str(e)
    print("test_sample_store: đạt")
