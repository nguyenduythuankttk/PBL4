"""Tự kiểm i18n_draft.py bằng server Google giả, không gọi mạng thật (CI chạy): python3 scripts/test_i18n_draft.py"""
import contextlib
import glob
import io
import json
import os
import sys
import tempfile
import threading
from http.server import BaseHTTPRequestHandler, HTTPServer

import i18n_build as b
import i18n_draft as d

assert d.mask("Còn %1$d giây, %s món {name} %%") == ("Còn [[0]] giây, [[1]] món [[2]] [[3]]", ["%1$d", "%s", "{name}", "%%"])
assert d.unmask("[[1]] dishes, [[0]] s", ["%1$d", "%2$s"]) == "%2$s dishes, %1$d s"
assert d.unmask("[[0]] dishes", ["%1$d", "%2$s"]) is None  # mất ký hiệu
assert d.unmask("[[0]] [[0]] [[1]]", ["%1$d", "%2$s"]) is None  # lặp ký hiệu

seen = []


class FakeGoogle(BaseHTTPRequestHandler):
    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        seen.append((self.path, self.headers.get("X-Goog-Api-Key"), body))
        out = [{"translatedText": "LOST" if "MẤT" in q else f"{body['target'].upper()}:{q}"} for q in body["q"]]
        data = json.dumps({"data": {"translations": out}}).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(data)

    def log_message(self, *a):
        pass


UI = ("file\tkey\tvi\ten\tja\tmax_len\tplatforms\tghi_chu\tja_reviewed\tandroid_attr\n"
      "strings.xml\t#\tchú thích\t\t\t\t\t\t\t\n"
      "strings.xml\tapp_name\tSAN\t\t\t\tapp\t\t0\ttranslatable=\"false\"\n"
      "strings.xml\tok\tĐồng ý\tOK\t\t\tapp\t\t0\t\n"
      "strings.xml\tn#one\t\t\t\t\tapp\t\t0\t\n"
      "strings.xml\tn#other\tCòn %1$d món\t\t\t\tapp\t\t0\t\n"
      "strings.xml\tbad\tMẤT %1$s\t\t\t\tapp\t\t0\t\n"
      "strings.xml\tnl\tDòng 1\\nDòng 2\t\t\t\tapp\t\t0\t\n")
FOODS = ("label\tlang\tname\tdescription\tingredients\treviewed\n"
         "pho\tvi\tPhở\tMón nước.\tbánh phở; thịt bò\t1\n"
         "pho\ten\tPho\t\t\t1\n"
         "pho\tja\t\t\t\t0\n")
META = "label\tregion\tvegetarian\tallergens\tdo_chac\tghi_chu\npho\tbac\tno\tfish_sauce\t\t\n"

with tempfile.TemporaryDirectory() as root:
    os.makedirs(f"{root}/i18n")
    for name, text in (("ui", UI), ("foods", FOODS), ("foods_meta", META)):
        with open(f"{root}/i18n/{name}.tsv", "w", encoding="utf-8") as f:
            f.write(text)
    srv = HTTPServer(("127.0.0.1", 0), FakeGoogle)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    b.ROOT, d.GOOGLE_URL = root, f"http://127.0.0.1:{srv.server_port}/v2"

    def run(*argv, key="khoa-thu"):
        sys.argv = ["i18n_draft.py", *argv]
        os.environ.pop("TRANSLATION_GOOGLE_API_KEY", None)
        if key:
            os.environ["TRANSLATION_GOOGLE_API_KEY"] = key
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            assert d.main() == 0
        return out.getvalue()

    # thiếu khoá: không gửi gì, không ghi gì, thoát 0
    assert "Chưa đặt TRANSLATION_GOOGLE_API_KEY" in run(key="") and not seen and not os.path.exists(f"{root}/i18n/_nhap")

    log = run()
    assert all(p == "/v2" and k == "khoa-thu" and body["source"] == "vi" for p, k, body in seen), "khoá chỉ ở header"
    sent = [q for _, _, body in seen for q in body["q"]]
    assert "SAN" not in sent and "Đồng ý" in sent  # translatable=false bỏ; "ok" vẫn dịch ja vì ja trống
    assert not any("fish_sauce" in q for q in sent), "không bao giờ gửi foods_meta (dị ứng)"
    assert "bỏ bad [en]" in log and "bỏ bad [ja]" in log

    (ui_out,) = glob.glob(f"{root}/i18n/_nhap/may-dich-*-ui.tsv")
    rows = {r[1]: r for r in (line.split("\t") for line in open(ui_out, encoding="utf-8").read().splitlines()[1:])}
    assert rows["ok"][3:5] == ["OK", "JA:Đồng ý"], "ô đã có (en) giữ nguyên, chỉ điền ô trống"
    assert rows["n#one"][2:5] == ["", "EN:Còn %1$d món", ""], "số nhiều one: từ vi của other, chỉ en"
    assert rows["n#other"][3:5] == ["EN:Còn %1$d món", "JA:Còn %1$d món"]
    assert rows["nl"][3] == "EN:Dòng 1\\nDòng 2" and rows["nl"][-1] == "google"
    assert "bad" not in rows and "app_name" not in rows and "#" not in rows

    (foods_out,) = glob.glob(f"{root}/i18n/_nhap/may-dich-*-foods.tsv")
    f_rows = {r[1]: r for r in (line.split("\t") for line in open(foods_out, encoding="utf-8").read().splitlines()[1:])}
    assert f_rows["en"][2:5] == ["Pho", "EN:Món nước.", "EN:bánh phở; EN:thịt bò"], "tên en có sẵn giữ nguyên"
    assert f_rows["ja"][2:5] == ["JA:Phở", "JA:Món nước.", "JA:bánh phở; JA:thịt bò"]
    for name, text in (("ui", UI), ("foods", FOODS), ("foods_meta", META)):
        assert open(f"{root}/i18n/{name}.tsv", encoding="utf-8").read() == text, f"{name}.tsv bị sửa"

    # hạn ký tự: gửi không quá --max-chars
    seen.clear()
    assert "hết hạn --max-chars 12" in run("--max-chars", "12")
    assert sum(len(q) for _, _, body in seen for q in body["q"]) <= 12
    srv.shutdown()
print("test_i18n_draft: qua")
