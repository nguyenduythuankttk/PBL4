"""Kiểm tra reporter.py không cần file model, không cần backend Go: python test_reporter.py

Dựng 1 server giả đóng vai Go, xem reporter gửi đúng hợp đồng POST /api/v1/devices/recognitions hay không.
"""
import json
import sys
import threading
import time
from email.parser import BytesParser
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import numpy as np

from reporter import TOPK, Reporter

received = []  # mỗi request: {"path", "key", "fields": {tên field: bytes}}
reply = {"code": 201}


class FakeGo(BaseHTTPRequestHandler):
    def do_POST(self):
        body = self.rfile.read(int(self.headers["Content-Length"]))
        msg = BytesParser().parsebytes(b"Content-Type: " + self.headers["Content-Type"].encode() + b"\r\n\r\n" + body)
        fields = {p.get_param("name", header="content-disposition"): p.get_payload(decode=True) for p in msg.get_payload()}
        received.append({"path": self.path, "key": self.headers.get("X-Device-Key"), "fields": fields})
        top = json.loads(fields["predictions"])[0]
        out = json.dumps({"scan_id": 7, "recognized": True, "threshold": 0.6,
                          "results": [{"food_name": "Bún bò Huế", "confidence": top["confidence"]}]}).encode()
        self.send_response(reply["code"])
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(out)))
        self.end_headers()
        self.wfile.write(out)

    def log_message(self, *args):  # không in log request ra màn hình
        pass


if __name__ == "__main__":
    # reporter in thông báo tiếng Việt: khi output bị chuyển hướng ra file/pipe trên Windows (bảng mã cp1252,
    # ví dụ lúc chạy trong CI hoặc `> log.txt`) thì print lỗi UnicodeEncodeError, nên ép UTF-8 cho bài test
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    httpd = ThreadingHTTPServer(("127.0.0.1", 0), FakeGo)
    threading.Thread(target=httpd.serve_forever, daemon=True).start()
    go_url = f"http://127.0.0.1:{httpd.server_port}/"  # dấu / cuối: reporter phải tự bỏ

    frame = np.zeros((240, 320, 3), np.uint8)  # khung hình BGR như stream_reader trả về
    # Classifier.predict trả tên lớp gốc + confidence, đã xếp giảm dần; ở đây 6 món để kiểm tra chỉ gửi TOPK món
    top = [("Bun bo Hue", 0.912345), ("Bun mam", 0.05), ("Pho", 0.02), ("Banh canh", 0.01), ("Mi quang", 0.005), ("Cao lau", 0.001)]

    # 1) chưa đặt device key: không gửi gì
    Reporter(go_url, device_key="").report(frame, top, 5)
    assert received == [], received

    # 2) gửi đúng hợp đồng. report() gửi ở luồng nền nên chờ tối đa 10 giây cho request tới server giả
    rep = Reporter(go_url, device_key="key-test")
    rep.report(frame, top, 5, threshold=0.65, model_version=2)
    deadline = time.monotonic() + 10
    while not received and time.monotonic() < deadline:
        time.sleep(0.05)
    assert len(received) == 1, received
    req = received[0]
    assert req["path"] == "/api/v1/devices/recognitions", req["path"]
    assert req["key"] == "key-test", req["key"]
    assert req["fields"]["image"][:3] == b"\xff\xd8\xff", "field image phải là JPEG"
    assert req["fields"]["frames_confirmed"] == b"5", req["fields"]["frames_confirmed"]
    # ngưỡng + version của model lúc chốt, như /predict (Go lưu theo scan: form "threshold", "model_version")
    assert req["fields"]["threshold"] == b"0.65" and req["fields"]["model_version"] == b"2", req["fields"]
    preds = json.loads(req["fields"]["predictions"])
    assert len(preds) == TOPK == 5, preds
    # label là mã món (khớp foods.label), confidence làm tròn 4 chữ số như web hiển thị
    assert preds[0] == {"label": "bun_bo_hue", "confidence": 0.9123}, preds[0]
    assert [p["label"] for p in preds] == ["bun_bo_hue", "bun_mam", "pho", "banh_canh", "mi_quang"], preds

    # 3) Go trả lỗi (bản Go cũ chưa có API -> 404, hoặc 500): không được làm sập luồng nhận diện
    for code in (404, 500):
        reply["code"] = code
        rep._send(b"\xff\xd8\xff", preds, 5)
    assert len(received) == 3
    # không có ngưỡng / version (bản gọi cũ): không gửi 2 trường này, Go dùng AI_MIN_CONFIDENCE
    assert "threshold" not in received[1]["fields"] and "model_version" not in received[1]["fields"]

    # 4) Go tắt hẳn: cũng chỉ in thông báo
    httpd.shutdown()
    httpd.server_close()
    rep._send(b"\xff\xd8\xff", preds, 5)
    print("ok")
