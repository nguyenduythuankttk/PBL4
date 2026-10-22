"""Gửi món đã chốt sang backend Go: POST /api/v1/devices/scans (header X-Device-Key, body JPEG).

Go lưu ảnh, gọi lại server.py /predict để lấy top-5, lưu vào scans -> web/app đọc qua GET /scans.
Chỉ gọi khi DecisionMaker báo just_confirmed (1 lần cho mỗi món), không gửi từng khung.
Gửi ở luồng nền: Go chậm hoặc mất mạng thì video vẫn chạy bình thường.
"""
import threading

import cv2
import requests

import config

TIMEOUT_S = 40  # Go chờ AI tối đa 30 giây, chừa thêm


class Reporter:
    def __init__(self, go_url=config.GO_URL, device_key=config.DEVICE_KEY):
        self.url = go_url.rstrip("/") + "/api/v1/devices/scans"
        self.device_key = device_key
        if not device_key:
            print("[reporter] chưa đặt PBL4_DEVICE_KEY -> chỉ nhận diện, không gửi sang Go")

    def report(self, frame, label, conf):
        """Gửi khung hình đã chốt (BGR). Trả về ngay, việc gửi chạy ở luồng nền."""
        if not self.device_key:
            return
        ok, buf = cv2.imencode(".jpg", frame, [cv2.IMWRITE_JPEG_QUALITY, 90])
        if not ok:
            print("[reporter] không nén được ảnh")
            return
        threading.Thread(target=self._send, args=(buf.tobytes(), label, conf), daemon=True).start()

    def _send(self, jpeg, label, conf):
        try:
            r = requests.post(self.url, data=jpeg, timeout=TIMEOUT_S,
                              headers={"Content-Type": "image/jpeg", "X-Device-Key": self.device_key})
        except requests.RequestException as e:
            print(f"[reporter] không gửi được sang Go: {e}")
            return
        if r.status_code != 201:
            print(f"[reporter] Go trả {r.status_code}: {r.text[:200]}")
            return
        scan = r.json()
        top = scan["results"][0] if scan.get("results") else None
        saved = f"{top['food_name']} {top['confidence']:.1%}" if top else "không khớp món nào trong DB (kiểm tra label)"
        print(f"[reporter] đã lưu scan #{scan['scan_id']}: {saved}  (lúc chốt: {label} {conf:.1%})")
