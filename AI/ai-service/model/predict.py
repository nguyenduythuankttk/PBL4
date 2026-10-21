"""Nhan dien 30 mon Viet. Can: onnxruntime, pillow, numpy.
Dat food30.onnx, labels.json, preprocess.json cung thu muc voi file nay."""
import json, io, numpy as np, onnxruntime as ort
from PIL import Image

_d = __file__.rsplit("/", 1)[0]
_sess = ort.InferenceSession(f"{_d}/food30.onnx", providers=["CPUExecutionProvider"])
_labels = [x["label"] for x in json.load(open(f"{_d}/labels.json", encoding="utf-8"))]
_p = json.load(open(f"{_d}/preprocess.json"))
_mean, _std = np.array(_p["mean"], np.float32), np.array(_p["std"], np.float32)

def _prep(img):
    img = img.convert("RGB")
    w, h = img.size
    s = _p["resize"] / min(w, h)
    img = img.resize((round(w*s), round(h*s)), Image.BICUBIC)
    w, h = img.size
    c = _p["crop"]
    l, t = (w - c) // 2, (h - c) // 2
    img = img.crop((l, t, l + c, t + c))
    a = (np.asarray(img, np.float32) / 255.0 - _mean) / _std
    return a.transpose(2, 0, 1)[None]

def predict(image_bytes, topk=5):
    x = _prep(Image.open(io.BytesIO(image_bytes)))
    logits = _sess.run(None, {"input": x})[0][0]
    e = np.exp(logits - logits.max()); p = e / e.sum()
    idx = p.argsort()[::-1][:topk]
    return [{"rank": i+1, "label": _labels[j], "confidence": float(p[j])} for i, j in enumerate(idx)]
