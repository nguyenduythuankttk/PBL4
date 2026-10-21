"""Tiền xử lý khung hình GIỐNG HỆT lúc train (đọc thông số từ preprocess.json).

BGR -> RGB, thu cạnh ngắn về 256 (bicubic của PIL), cắt giữa 224x224,
chia 255, chuẩn hóa mean/std, đổi HWC -> CHW, thêm chiều batch.
"""
import json

import cv2
import numpy as np
from PIL import Image

_INTERP = {"bicubic": Image.Resampling.BICUBIC, "bilinear": Image.Resampling.BILINEAR}


class Preprocessor:
    def __init__(self, config_path):
        p = json.loads(config_path.read_text(encoding="utf-8"))
        self.resize = p["resize"]
        self.crop = p["crop"]
        self.interp = _INTERP[p["interpolation"]]
        self.mean = np.array(p["mean"], np.float32)
        self.std = np.array(p["std"], np.float32)

    def __call__(self, frame_bgr):
        # OpenCV cho ảnh BGR, model được train bằng ảnh RGB
        img = Image.fromarray(cv2.cvtColor(frame_bgr, cv2.COLOR_BGR2RGB))
        # Thu nhỏ bằng PIL như lúc train (bicubic của OpenCV cho kết quả hơi khác)
        w, h = img.size
        s = self.resize / min(w, h)
        img = img.resize((round(w * s), round(h * s)), self.interp)
        w, h = img.size
        left, top = (w - self.crop) // 2, (h - self.crop) // 2
        img = img.crop((left, top, left + self.crop, top + self.crop))
        x = (np.asarray(img, np.float32) / 255.0 - self.mean) / self.std
        return x.transpose(2, 0, 1)[None]  # (1, 3, 224, 224)
