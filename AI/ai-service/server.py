"""HTTP service cho backend Go gọi:

  POST /predict              ảnh app tải lên (form-data field "file", hoặc ảnh thô trong body)
                             -> {"predictions": [{"label": "bun_bo_hue", "confidence": 0.92}, ...]}
  POST /frames/<device_id>   1 khung JPEG thô của camera ESP32 (ESP gửi Go /devices/frames, Go chuyển sang đây).
                             Logic chốt (decision.py) chạy RIÊNG cho từng camera: cùng 1 món vượt ngưỡng
                             CONFIRM_FRAMES khung liền thì chốt. Trả về:
                             {"status": "none|confirming|confirmed", "streak": 3, "just_confirmed": false,
                              "top": [khung này], "result": [trung bình các khung đã chốt, chỉ khi just_confirmed]}
                             confirming = đang gom khung (ESP gửi nhanh hơn). Go lưu scan với "result" đúng 1 lần,
                             lúc just_confirmed, không đoán lại.
  POST /frames/<device_id>/reset   xoá trạng thái chốt của camera đó, trả {"status": "reset"}. Go gọi lúc máy quét
                             bấm "Quét" (POST /devices/scan-start): kiosk tắt camera giữa 2 lượt nên không thấy
                             món bị nhấc ra; không xoá thì quét lại cùng món không bao giờ just_confirmed.
label = mã món (labels_map.to_dish_code), phải khớp cột foods.label trong database.

Chạy:
  python server.py                  # http://0.0.0.0:8001, backend đặt AI_URL=http://localhost:8001
  python server.py --port 9000
Cổng 8000 đã dành cho web admin (Vite) nên mặc định dùng 8001.
"""
import argparse
import json
import threading
from email.parser import BytesParser
from http.server import BaseHTTPRequestHandler

import cv2
import numpy as np

import config
from console import use_utf8_output
from decision import DecisionMaker
from http_util import bind_or_exit
from labels_map import to_dish_code

TOPK = 5
MAX_BODY = 6 << 20  # backend giới hạn ảnh 5 MB, chừa thêm cho header multipart
FRAMES = "/frames/"
RESET = "/reset"
prep = clf = None  # model, nạp trong main()
# ponytail: trạng thái chốt từng camera nằm trong RAM; khởi động lại server.py thì camera đếm lại từ đầu
deciders: dict[str, DecisionMaker] = {}
deciders_lock = threading.Lock()


def read_image(content_type, body):
    """Lấy bytes ảnh: field "file" nếu là multipart, ngược lại cả body là ảnh."""
    if not content_type.startswith("multipart/form-data"):
        return body
    msg = BytesParser().parsebytes(b"Content-Type: " + content_type.encode() + b"\r\n\r\n" + body)
    for part in msg.get_payload():
        if part.get_param("name", header="content-disposition") == "file":
            return part.get_payload(decode=True)
    return None


def predictions(top):
    return [{"label": to_dish_code(lb), "confidence": round(c, 4)} for lb, c in top]


def decide(device, top):
    """Đưa top-k của 1 khung vào logic chốt của camera `device`, trả trạng thái cho Go."""
    with deciders_lock:
        d = deciders.setdefault(device, DecisionMaker(config.CONF_THRESHOLD, config.CONFIRM_FRAMES, config.RESET_FRAMES))
        dec = d.update(top)
    # confirming = đang gom khung của 1 ứng viên (kể cả khi đổi món mà chưa nhấc món cũ ra)
    status = "confirming" if 0 < dec.streak < config.CONFIRM_FRAMES else "confirmed" if dec.confirmed else "none"
    out = {"status": status, "streak": dec.streak, "just_confirmed": dec.just_confirmed, "top": predictions(top)}
    if dec.just_confirmed:
        out["result"] = predictions(dec.result)
        print(f"[CHỐT] camera {device}: {out['result'][0]['label']} {out['result'][0]['confidence']:.1%}"
              f" (trung bình {config.CONFIRM_FRAMES} khung)")
    return out


class Handler(BaseHTTPRequestHandler):
    def _json(self, code, obj):
        data = json.dumps(obj).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_GET(self):
        if self.path == "/health":
            return self._json(200, {"status": "ok"})
        self._json(404, {"error": "not found"})

    def log_message(self, fmt, *args):
        if FRAMES not in self.path:  # camera gửi vài khung mỗi giây, không ghi log từng khung
            super().log_message(fmt, *args)

    def do_POST(self):
        device = self.path[len(FRAMES):] if self.path.startswith(FRAMES) else ""
        if self.path != "/predict" and not device:
            return self._json(404, {"error": "not found"})
        if device.endswith(RESET):  # Go gọi lúc máy quét bấm "Quét": lượt mới đếm khung từ 0
            with deciders_lock:
                deciders.pop(device[:-len(RESET)], None)
            return self._json(200, {"status": "reset"})
        size = int(self.headers.get("Content-Length") or 0)
        if not 0 < size <= MAX_BODY:
            return self._json(400 if size == 0 else 413, {"error": "image required (max 5MB)"})
        body = self.rfile.read(size)
        image = body if device else read_image(self.headers.get("Content-Type", ""), body)
        frame = cv2.imdecode(np.frombuffer(image or b"", np.uint8), cv2.IMREAD_COLOR) if image else None
        if frame is None:
            return self._json(400, {"error": "cannot decode image"})
        top = clf.predict(prep(frame), topk=TOPK)
        self._json(200, decide(device, top) if device else {"predictions": predictions(top)})


def main():
    use_utf8_output()  # chuyển hướng log ra file thì print tiếng Việt không làm dừng service
    ap = argparse.ArgumentParser(description="AI service nhận diện món cho backend Go")
    ap.add_argument("--host", default="0.0.0.0")
    ap.add_argument("--port", type=int, default=8001)
    args = ap.parse_args()
    # mở cổng trước khi nạp model: cổng bị trùng thì báo lỗi ngay
    server = bind_or_exit(args.host, args.port, Handler, "server.py")

    from classifier import Classifier
    from preprocess import Preprocessor

    global prep, clf
    prep = Preprocessor(config.MODEL_DIR / "preprocess.json")
    clf = Classifier(config.MODEL_DIR)
    # ponytail: onnxruntime chạy song song từ nhiều luồng được; tải nặng thì đặt sau hàng đợi / nhiều process
    print(f"AI service: http://{args.host}:{args.port}  /predict (ảnh app), /frames/<device_id> (camera)  (Ctrl+C để dừng)")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
