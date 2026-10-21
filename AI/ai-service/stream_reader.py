"""Đọc khung hình liên tục ở luồng nền, luôn giữ khung MỚI NHẤT.

Vì sao cần luồng nền: camera phát 10-25 khung/giây nhưng model chỉ chạy ~4 lần/giây.
Nếu đọc tuần tự, khung cũ dồn lại trong bộ đệm và hình hiển thị bị trễ dần.
"""
import os
import threading

import cv2
import numpy as np
import requests


class LatestFrameReader:
    def __init__(self, source):
        self.source = source
        self._frame = None
        self._frame_id = 0
        self._lock = threading.Lock()
        self._stop = threading.Event()
        self._thread = threading.Thread(target=self._run, daemon=True)

    def start(self):
        self._thread.start()
        return self

    def stop(self):
        self._stop.set()

    def read(self):
        """Trả về (số thứ tự khung, bản sao khung mới nhất BGR). Khung = None nếu chưa có."""
        with self._lock:
            return self._frame_id, (None if self._frame is None else self._frame.copy())

    def _set(self, frame):
        with self._lock:
            self._frame = frame
            self._frame_id += 1

    def _run(self):
        # Mất kết nối (WiFi chập chờn, ESP32 khởi động lại) -> tự kết nối lại
        while not self._stop.is_set():
            try:
                if isinstance(self.source, str) and self.source.startswith("http"):
                    self._read_mjpeg()
                else:
                    self._read_opencv()
            except Exception as e:
                print(f"[stream] lỗi: {e} -> thử kết nối lại sau 2 giây")
            self._stop.wait(2)

    def _read_mjpeg(self):
        # Luồng MJPEG của ESP32 = các ảnh JPEG nối tiếp nhau.
        # Mỗi ảnh JPEG bắt đầu bằng 2 byte FF D8 và kết thúc bằng FF D9.
        with requests.get(self.source, stream=True, timeout=5) as r:
            r.raise_for_status()
            print(f"[stream] đã kết nối {self.source}")
            buf = b""
            for chunk in r.iter_content(chunk_size=4096):
                if self._stop.is_set():
                    return
                buf += chunk
                start = buf.find(b"\xff\xd8")
                end = buf.find(b"\xff\xd9", start + 2)
                if start != -1 and end != -1:
                    jpg, buf = buf[start:end + 2], buf[end + 2:]
                    frame = cv2.imdecode(np.frombuffer(jpg, np.uint8), cv2.IMREAD_COLOR)
                    if frame is not None:
                        self._set(frame)
        raise ConnectionError("luồng bị ngắt")

    def _read_opencv(self):
        # Webcam trên Windows: CAP_DSHOW mở nhanh hơn backend mặc định
        backend = cv2.CAP_DSHOW if isinstance(self.source, int) and os.name == "nt" else cv2.CAP_ANY
        cap = cv2.VideoCapture(self.source, backend)
        if not cap.isOpened():
            raise ConnectionError(f"không mở được nguồn {self.source}")
        print(f"[stream] đã mở {self.source}")
        try:
            while not self._stop.is_set():
                ok, frame = cap.read()
                if not ok:
                    raise ConnectionError("không đọc được khung hình")
                self._set(frame)
        finally:
            cap.release()
