"""Kiểm tra server.py không cần file model: python test_server.py"""
import json
import threading
import urllib.request
from http.server import ThreadingHTTPServer

import cv2
import numpy as np

import config
import server


class FakeClassifier:
    def predict(self, x, topk=3):
        return [("Bun bo Hue", 0.9), ("Pho", 0.1)][:topk]


def multipart(field, data):
    b = b"BOUNDARY"
    body = (b"--" + b + b'\r\nContent-Disposition: form-data; name="' + field.encode()
            + b'"; filename="image"\r\nContent-Type: application/octet-stream\r\n\r\n' + data + b"\r\n--" + b + b"--\r\n")
    return "multipart/form-data; boundary=BOUNDARY", body


def post(url, ctype, body):
    req = urllib.request.Request(url, body, {"Content-Type": ctype})
    try:
        with urllib.request.urlopen(req) as r:
            return r.status, json.loads(r.read())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read())


if __name__ == "__main__":
    jpg = cv2.imencode(".jpg", np.zeros((240, 320, 3), np.uint8))[1].tobytes()
    assert server.read_image(*multipart("file", jpg)) == jpg
    assert server.read_image(*multipart("other", jpg)) is None
    assert server.read_image("image/jpeg", jpg) == jpg

    server.prep, server.clf = (lambda frame: frame), FakeClassifier()
    httpd = ThreadingHTTPServer(("127.0.0.1", 0), server.Handler)
    threading.Thread(target=httpd.serve_forever, daemon=True).start()
    url = f"http://127.0.0.1:{httpd.server_port}/predict"

    code, out = post(url, *multipart("file", jpg))
    assert code == 200 and out["predictions"][0] == {"label": "bun_bo_hue", "confidence": 0.9}, out
    # 26/11: thêm ngưỡng + version của model đang chạy (classifier giả không có -> giá trị dự phòng)
    assert out["threshold"] == config.CONF_THRESHOLD and out["model_version"] == 1, out
    assert post(url, "image/jpeg", jpg)[0] == 200
    assert post(url, "image/jpeg", b"not an image")[0] == 400

    # camera: 1 khung/lần vào /frames/<device_id>; chốt đúng 1 lần sau CONFIRM_FRAMES khung liền cùng món; mỗi camera đếm riêng
    frames = f"http://127.0.0.1:{httpd.server_port}/frames/7"
    outs = [post(frames, "image/jpeg", jpg)[1] for _ in range(config.CONFIRM_FRAMES + 1)]
    assert outs[0]["status"] == "confirming" and outs[0]["streak"] == 1 and not outs[0]["just_confirmed"], outs[0]
    done = outs[config.CONFIRM_FRAMES - 1]
    assert done["just_confirmed"] and done["status"] == "confirmed", done
    assert done["threshold"] == config.CONF_THRESHOLD and done["model_version"] == 1, done
    assert done["result"][0] == {"label": "bun_bo_hue", "confidence": 0.9} and len(done["result"]) == 2, done
    assert outs[-1]["status"] == "confirmed" and not outs[-1]["just_confirmed"] and "result" not in outs[-1], outs[-1]
    assert post(f"http://127.0.0.1:{httpd.server_port}/frames/8", "image/jpeg", jpg)[1]["streak"] == 1
    assert post(f"http://127.0.0.1:{httpd.server_port}/frames/", "image/jpeg", jpg)[0] == 404
    assert post(frames, "image/jpeg", b"not an image")[0] == 400

    # máy quét bấm "Quét" lần 2 cùng món: Go gọi /reset -> chốt lại được; camera khác giữ nguyên chuỗi khung
    again = [post(frames, "image/jpeg", jpg)[1] for _ in range(config.CONFIRM_FRAMES)]
    assert not any(o["just_confirmed"] for o in again), again  # không reset: món vẫn nằm đó, không chốt lại
    assert post(frames + "/reset", "", b"") == (200, {"status": "reset"})
    again = [post(frames, "image/jpeg", jpg)[1] for _ in range(config.CONFIRM_FRAMES)]
    assert again[0]["streak"] == 1 and again[-1]["just_confirmed"] and "result" in again[-1], again
    assert post(f"http://127.0.0.1:{httpd.server_port}/frames/9/reset", "", b"")[0] == 200  # camera chưa gửi khung nào
    assert post(f"http://127.0.0.1:{httpd.server_port}/frames/8", "image/jpeg", jpg)[1]["streak"] == 2
    httpd.shutdown()
    print("ok")
