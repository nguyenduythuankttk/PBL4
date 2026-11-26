"""Gửi món đã chốt sang backend Go: POST /api/v1/devices/recognitions (header X-Device-Key, multipart/form-data).

Gửi khung hình lúc chốt + top-5 dự đoán + số khung đã chốt. Go LƯU ĐÚNG các con số này, không gọi lại
server.py /predict. Bản cũ chỉ gửi ảnh cho Go đoán lại: ảnh đã nén JPEG nên confidence lệch vài %,
có khi ra món khác (hoặc tụt dưới ngưỡng) so với món vừa chốt trên màn hình.
Web/app đọc kết quả qua GET /scans.

Chỉ gọi khi DecisionMaker báo just_confirmed (1 lần cho mỗi món), không gửi từng khung.
Gửi ở luồng nền: Go chậm hoặc mất mạng thì video vẫn chạy bình thường.
"""
import json
import threading

import cv2
import requests

import config
from labels_map import to_dish_code

TIMEOUT_S = 15  # Go chỉ lưu ảnh + ghi DB, không còn chờ AI
TOPK = 5        # số dự đoán gửi kèm; Go giữ tối đa 5 kết quả cho mỗi scan


class Reporter:
    def __init__(self, go_url=config.GO_URL, device_key=config.DEVICE_KEY):
        self.url = go_url.rstrip("/") + "/api/v1/devices/recognitions"
        self.device_key = device_key
        if not device_key:
            print("[reporter] chưa đặt PBL4_DEVICE_KEY -> chỉ nhận diện, không gửi sang Go")

    def report(self, frame, top, frames_confirmed, threshold=None, model_version=None):
        """Gửi khung hình đã chốt (BGR) kèm kết quả. Trả về ngay, việc gửi chạy ở luồng nền.

        top: [(tên lớp gốc, confidence), ...] như Classifier.predict trả về, phần tử đầu là món vừa chốt.
        frames_confirmed: số lần đoán liên tiếp món đó vượt ngưỡng (Decision.streak).
        threshold, model_version: ngưỡng + version của model lúc chốt (như /predict trả). Go lưu theo từng scan;
        thiếu (None) thì không gửi, Go dùng AI_MIN_CONFIDENCE như cũ.
        """
        if not self.device_key:
            return
        ok, buf = cv2.imencode(".jpg", frame, [cv2.IMWRITE_JPEG_QUALITY, 90])
        if not ok:
            print("[reporter] không nén được ảnh")
            return
        # label = mã món (khớp foods.label); làm tròn 4 chữ số như demo_web.py hiển thị,
        # để con số lưu trong DB trùng con số trên màn hình lúc chốt
        predictions = [{"label": to_dish_code(lb), "confidence": round(c, 4)} for lb, c in top[:TOPK]]
        meta = {}
        if threshold is not None:
            meta["threshold"] = f"{float(threshold):g}"
        if model_version is not None:
            meta["model_version"] = str(int(model_version))
        threading.Thread(target=self._send, args=(buf.tobytes(), predictions, frames_confirmed, meta), daemon=True).start()

    def _send(self, jpeg, predictions, frames_confirmed, meta=None):
        data = {"predictions": json.dumps(predictions), "frames_confirmed": str(frames_confirmed), **(meta or {})}
        try:
            r = requests.post(self.url, timeout=TIMEOUT_S, headers={"X-Device-Key": self.device_key},
                              files={"image": ("frame.jpg", jpeg, "image/jpeg")}, data=data)
        except requests.RequestException as e:
            print(f"[reporter] không gửi được sang Go: {e}")
            return
        if r.status_code == 404:
            print("[reporter] Go trả 404: Server đang chạy bản cũ, chưa có /devices/recognitions -> cập nhật rồi chạy lại Server")
            return
        if r.status_code != 201:
            print(f"[reporter] Go trả {r.status_code}: {r.text[:200]}")
            return
        scan = r.json()
        sent = f"{predictions[0]['label']} {predictions[0]['confidence']:.1%}"
        top = scan["results"][0] if scan.get("results") else None
        if top is None:
            saved = "không khớp món nào trong DB (kiểm tra cột Label của món trên web admin)"
        else:
            saved = f"{top['food_name']} {top['confidence']:.1%}"
            if not scan.get("recognized", True):
                saved += f" nhưng DƯỚI ngưỡng {scan.get('threshold')} mà Go lưu cho scan (AI gửi {data.get('threshold', 'không gửi')})"
        print(f"[reporter] đã lưu scan #{scan['scan_id']}: {saved}  (lúc chốt: {sent})")
