"""Gửi món đã chốt sang backend Go: POST /api/v1/devices/recognitions (header X-Device-Key, multipart).

Gửi ảnh khung vừa chốt + top-5 đã lấy trung bình trên CONFIRM_FRAMES khung (decision.py).
Go chỉ lưu, KHÔNG gọi lại AI, nên con số lưu DB đúng bằng con số lúc chốt -> web/app đọc qua GET /scans.
Chỉ gọi khi DecisionMaker báo just_confirmed (1 lần cho mỗi món), không gửi từng khung.
Gửi ở luồng nền: Go chậm hoặc mất mạng thì video vẫn chạy bình thường.
"""
import json
import threading

import cv2
import requests

import config
from labels_map import to_dish_code

TIMEOUT_S = 15  # Go chỉ lưu ảnh + ghi DB, không chờ AI


class Reporter:
    def __init__(self, go_url=config.GO_URL, device_key=config.DEVICE_KEY):
        self.url = go_url.rstrip("/") + "/api/v1/devices/recognitions"
        self.device_key = device_key
        if not device_key:
            print("[reporter] chưa đặt PBL4_DEVICE_KEY -> chỉ nhận diện, không gửi sang Go")

    def report(self, frame, result):
        """frame: khung vừa chốt (BGR); result: Decision.result. Trả về ngay, việc gửi chạy ở luồng nền."""
        if not self.device_key:
            return
        ok, buf = cv2.imencode(".jpg", frame, [cv2.IMWRITE_JPEG_QUALITY, 90])
        if not ok:
            print("[reporter] không nén được ảnh")
            return
        predictions = [{"label": to_dish_code(lb), "confidence": round(c, 4)} for lb, c in result]
        threading.Thread(target=self._send, args=(buf.tobytes(), predictions), daemon=True).start()

    def _send(self, jpeg, predictions):
        try:
            r = requests.post(self.url, timeout=TIMEOUT_S, headers={"X-Device-Key": self.device_key},
                              files={"image": ("frame.jpg", jpeg, "image/jpeg")},
                              data={"predictions": json.dumps(predictions)})
        except requests.RequestException as e:
            print(f"[reporter] không gửi được sang Go: {e}")
            return
        if r.status_code != 201:
            # 422 = label món chưa có trong DB (kiểm tra cột Label của món trên web admin)
            print(f"[reporter] Go trả {r.status_code}: {r.text[:200]}")
            return
        scan = r.json()
        top = scan["results"][0]
        print(f"[reporter] đã lưu scan #{scan['scan_id']}: {top['food_name']} {top['confidence']:.1%}")
