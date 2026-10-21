"""Chạy model ONNX, trả về top-k (tên món, confidence)."""
import json

import numpy as np
import onnxruntime as ort


class Classifier:
    def __init__(self, model_dir):
        self.session = ort.InferenceSession(str(model_dir / "food30.onnx"), providers=["CPUExecutionProvider"])
        self.input_name = self.session.get_inputs()[0].name
        labels = json.loads((model_dir / "labels.json").read_text(encoding="utf-8"))
        self.labels = [x["label"] for x in sorted(labels, key=lambda x: x["index"])]
        n_out = self.session.get_outputs()[0].shape[-1]
        if n_out != len(self.labels):
            raise ValueError(f"model có {n_out} lớp nhưng labels.json có {len(self.labels)} tên")

    def predict(self, x, topk=3):
        logits = self.session.run(None, {self.input_name: x})[0][0]
        # Model trả logits (điểm thô) -> softmax để ra xác suất, tổng = 100%
        e = np.exp(logits - logits.max())
        probs = e / e.sum()
        idx = probs.argsort()[::-1][:topk]
        return [(self.labels[i], float(probs[i])) for i in idx]
