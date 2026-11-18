"""Tự kiểm luật số nhiều + kiosk của i18n_build.py (CI chạy): python3 scripts/test_i18n_build.py"""
import i18n_build as b

HEAD = ("file", "key", "vi", "en", "ja", "max_len", "platforms", "ghi_chu", "ja_reviewed", "android_attr")


def row(key, vi="", en="", ja="", platforms="app"):
    return dict(zip(HEAD, ("strings.xml", key, vi, en, ja, "", platforms, "", "1", "")), _line=2)


def errors(*rows):
    return b.check(list(rows), [], [], {})[0]


good = [row("n#one", en="%1$d dish"), row("n#other", "%1$d món", "%1$d dishes", "%1$d品")]
assert errors(*good) == [], errors(*good)

xml = b.app_files(good)
assert '<plurals name="n">\n        <item quantity="other">%1$d món</item>\n    </plurals>' in xml[f"{b.APP_RES}/values/strings.xml"]
assert '<item quantity="one">%1$d dish</item>\n        <item quantity="other">%1$d dishes</item>' in xml[f"{b.APP_RES}/values-en/strings.xml"]
assert 'quantity="one"' not in xml[f"{b.APP_RES}/values-ja/strings.xml"]

web = [dict(r, platforms="app,web") for r in good]
assert '"n": {\n    "one": "%1$d dish",\n    "other": "%1$d dishes"\n  }' in b.web_files(web)[f"{b.WEB_DIR}/en.json"]
# thiếu en -> lùi về dạng other tiếng Việt cho mọi dạng tiếng Anh cần (app không thiếu quantity "one")
no_en = [row("n#one"), row("n#other", "%1$d món")]
assert '<item quantity="one">%1$d món</item>' in b.app_files(no_en)[f"{b.APP_RES}/values-en/strings.xml"]

bad = {
    "vi có one": [row("n#one", vi="%1$d món", en="%1$d dish"), good[1]],
    "ja có one": [row("n#one", en="%1$d dish", ja="%1$d品"), good[1]],
    "en thiếu one": [row("n#other", "%1$d món", "%1$d dishes")],
    "giữ chỗ khác giữa các dạng": [row("n#one", en="%1$s dish"), good[1]],
    "dạng lạ": [*good, row("n#few", en="%1$d dishes")],
    "kiosk dùng số nhiều": [dict(r, platforms="kiosk") for r in good],
    "chuỗi thường trùng tên số nhiều": [*good, row("n", "%1$d món")],
    "kiosk dùng %1$s": [row("kiosk_x", "Mã lỗi: %1$s", platforms="kiosk")],
}
for name, rows in bad.items():
    assert errors(*rows), f"không bắt được: {name}"
print(f"test_i18n_build: {len(bad) + 1} trường hợp đúng")
