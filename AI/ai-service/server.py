"""HTTP service cho backend Go gọi: POST /predict (form-data field "file", hoặc ảnh thô trong body).

Trả về: {"predictions": [{"label": "bun_bo_hue", "confidence": 0.92}, ...]}
label = mã món (labels_map.to_dish_code), phải khớp cột foods.label trong database.

Chạy:
  python server.py                  # http://127.0.0.1:8001, backend (cùng máy) đặt AI_URL=http://localhost:8001
  python server.py --port 9000
  python server.py --host 0.0.0.0   # chỉ khi Go chạy ở máy khác: mọi máy trong LAN gọi được /predict
Chỉ Go gọi service này (ảnh tải lên từ app). Camera ESP32 đi qua demo_web.py, không qua đây.
Cổng 8000 đã dành cho web admin (Vite) nên mặc định dùng 8001.
"""
import argparse
import json
from email.parser import BytesParser
from http.server import BaseHTTPRequestHandler

import cv2
import numpy as np

import config
from http_util import bind_or_exit
from labels_map import to_dish_code

TOPK = 5
MAX_BODY = 6 << 20  # backend giới hạn ảnh 5 MB, chừa thêm cho header multipart
prep = clf = None  # model, nạp trong main()


def read_image(content_type, body):
    """Lấy bytes ảnh: field "file" nếu là multipart, ngược lại cả body là ảnh."""
    if not content_type.startswith("multipart/form-data"):
        return body
    msg = BytesParser().parsebytes(b"Content-Type: " + content_type.encode() + b"\r\n\r\n" + body)
    for part in msg.get_payload():
        if part.get_param("name", header="content-disposition") == "file":
            return part.get_payload(decode=True)
    return None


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

    def do_POST(self):
        if self.path != "/predict":
            return self._json(404, {"error": "not found"})
        size = int(self.headers.get("Content-Length") or 0)
        if not 0 < size <= MAX_BODY:
            return self._json(400 if size == 0 else 413, {"error": "image required (max 5MB)"})
        image = read_image(self.headers.get("Content-Type", ""), self.rfile.read(size))
        frame = cv2.imdecode(np.frombuffer(image or b"", np.uint8), cv2.IMREAD_COLOR) if image else None
        if frame is None:
            return self._json(400, {"error": "cannot decode image"})
        top = clf.predict(prep(frame), topk=TOPK)
        self._json(200, {"predictions": [{"label": to_dish_code(lb), "confidence": round(c, 4)} for lb, c in top]})


def main():
    ap = argparse.ArgumentParser(description="AI service nhận diện món cho backend Go")
    ap.add_argument("--host", default="127.0.0.1", help="0.0.0.0 = mở cho cả mạng LAN (không có xác thực)")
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
    print(f"AI service: http://{args.host}:{args.port}/predict  (Ctrl+C để dừng)")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
