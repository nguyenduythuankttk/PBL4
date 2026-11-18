#!/usr/bin/env python3
"""
Một nguồn bản dịch (HOP-DONG-DA-NGON-NGU mục 5): đọc i18n/*.tsv, sinh file cho app, web, kiosk và file import món.

  python3 scripts/i18n_build.py                     sinh mọi đầu ra
  python3 scripts/i18n_build.py --targets web,kiosk  chỉ sinh vài đầu ra (app | web | kiosk | foods)
  python3 scripts/i18n_build.py --check              chỉ kiểm, không ghi gì (CI). Lỗi -> mã thoát 1
  python3 scripts/i18n_build.py --root /tmp/x        ghi đầu ra dưới thư mục khác (để so sánh)

ui.tsv: file | key | vi | en | ja | max_len | platforms | ghi_chu | ja_reviewed | android_attr
  - file: tên file strings*.xml của app (trống = không thuộc app). key "#" = dòng chú thích, "#!" = chú thích đầu file,
    key trống = dòng trống: giữ để strings.xml sinh ra giống hệt file viết tay trước đây.
  - Trong ô, "\\n" = xuống dòng. Chữ để nguyên (không thoát kiểu Android): script tự thoát ' " & < khi sinh XML.
Chỉ dùng thư viện chuẩn để CI chạy được ngay.
"""
import argparse
import json
import os
import re
import sys
import unicodedata

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LANGS = ("vi", "en", "ja")
GEN = "FILE SINH TỰ ĐỘNG — sửa i18n/*.tsv rồi chạy: python3 scripts/i18n_build.py"
GEN_XML = f"<!-- {GEN} -->\n"
APP_RES = "Mobile/app-v2/src/main/res"
WEB_DIR = "Web/js/shared/i18n"
KIOSK_H = "Firmware/esp32-cam/kiosk_strings.h"
KIOSK_CHARS = "Firmware/esp32-cam/fonts/chars.txt"
FOODS_JSON = "i18n/build/foods_import.json"
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[sd]|%%|\{[a-z_]+\}")
REGIONS = {"", "bac", "trung", "nam"}
VEGETARIAN = {"", "yes", "no", "depends"}


def read_tsv(name):
    path = os.path.join(ROOT, "i18n", name)
    with open(path, encoding="utf-8") as f:
        lines = f.read().split("\n")
    head = lines[0].split("\t")
    rows = []
    for n, line in enumerate(lines[1:], start=2):
        if line == "":
            continue
        cells = line.split("\t")
        if len(cells) != len(head):
            sys.exit(f"{name}:{n}: có {len(cells)} cột, cần {len(head)} ({' | '.join(head)})")
        rows.append(dict(zip(head, (c.replace("\\n", "\n") for c in cells)), _line=n))
    return rows


def is_text(r):
    return r["key"] not in ("", "#", "#!")


def translatable(r):
    return 'translatable="false"' not in r.get("android_attr", "")


def text(r, lang):
    """Lùi về tiếng Việt khi thiếu bản dịch (hợp đồng mục 1.4)."""
    return r[lang] or r["vi"]


def width(s):
    """Số ký tự cho max_len: chữ rộng (Nhật, Hán) tính 2."""
    return sum(2 if unicodedata.east_asian_width(ch) in "WF" else 1 for ch in s)


# ---------------- app: strings*.xml ----------------

def android_escape(s):
    """Chữ thật -> nội dung <string> của Android. Có dấu cách ở đầu / cuối / liền nhau thì bọc "…" để Android giữ nguyên."""
    keep_spaces = s != s.strip() or "  " in s
    s = s.replace("\\", "\\\\").replace("&", "&amp;").replace("<", "&lt;").replace('"', '\\"').replace("\n", "\\n")
    if keep_spaces:
        return f'"{s}"'  # trong ngoặc kép, dấu ' không cần thoát
    s = s.replace("'", "\\'")
    return "\\" + s if s[:1] in ("@", "?") else s


def app_files(rows):
    files = {}
    for r in rows:
        if r["file"] and ("app" in r["platforms"].split(",") or not is_text(r)):
            files.setdefault(r["file"], []).append(r)
    out = {}
    for fname, items in files.items():
        for lang in LANGS:
            lines, header = [], None
            for r in items:
                if r["key"] == "#!":
                    header = r["vi"]
                elif r["key"] == "":
                    lines.append("")
                elif r["key"] == "#":
                    lines.append(f"    <!--{r['vi']}-->")
                elif lang == "vi" or translatable(r):
                    attr = f" {r['android_attr']}" if r["android_attr"] else ""
                    lines.append(f'    <string name="{r["key"]}"{attr}>{android_escape(text(r, lang))}</string>')
            folder = "values" if lang == "vi" else f"values-{lang}"
            top = f"<!--{header}-->\n" if header is not None and lang == "vi" else ""
            out[f"{APP_RES}/{folder}/{fname}"] = (
                '<?xml version="1.0" encoding="utf-8"?>\n' + GEN_XML + top + "<resources>" + render_body(lines) + "</resources>\n"
            )
    return out


def render_body(lines):
    out, blank = "", False
    for ln in lines:
        if ln == "":
            blank = True
            continue
        out += ("\n\n" if blank else "\n") + ln
        blank = False
    return out + "\n"


# ---------------- web: JSON ----------------

def web_files(rows):
    web = [r for r in rows if is_text(r) and "web" in r["platforms"].split(",")]
    return {
        f"{WEB_DIR}/{lang}.json": json.dumps({"_generated": GEN, **{r["key"]: text(r, lang) for r in web}}, ensure_ascii=False, indent=2) + "\n"
        for lang in LANGS
    }


# ---------------- kiosk: C header + tập ký tự cho phông ----------------

def c_str(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n") + '"'


def kiosk_files(rows, foods):
    kiosk = [r for r in rows if is_text(r) and "kiosk" in r["platforms"].split(",")]
    labels = sorted({f["label"] for f in foods})
    name = {(f["label"], f["lang"]): f["name"] for f in foods}
    food_name = lambda label, lang: name.get((label, lang)) or name[(label, "vi")]
    enum = lambda key: "S_" + key.removeprefix("kiosk_").upper()
    h = [f"// {GEN}", "// Chữ cố định màn kiosk + tên 30 món (dùng khi mất mạng; có mạng thì lấy food.names từ server).", "#pragma once", "",
         "enum KioskLang { LANG_VI, LANG_EN, LANG_JA, LANG_COUNT };", "",
         "enum KioskStr {", *[f"  {enum(r['key'])}," for r in kiosk], "  S_COUNT", "};", "",
         "static const char* const KIOSK_STR[LANG_COUNT][S_COUNT] = {"]
    for lang in LANGS:
        h += [f"  {{  // {lang}", *[f"    {c_str(text(r, lang))}," for r in kiosk], "  },"]
    h += ["};", "", f"#define FOOD_COUNT {len(labels)}",
          "static const char* const FOOD_LABEL[FOOD_COUNT] = {", *[f'  "{l}",' for l in labels], "};",
          "static const char* const FOOD_NAME[LANG_COUNT][FOOD_COUNT] = {"]
    for lang in LANGS:
        h += [f"  {{  // {lang}", *[f"    {c_str(food_name(l, lang))}," for l in labels], "  },"]
    h += ["};", ""]
    used = "".join(text(r, lang) for r in kiosk for lang in LANGS) + "".join(food_name(l, lang) for l in labels for lang in LANGS)
    chars = "".join(sorted(set(used) | {chr(c) for c in range(32, 127)}))
    return {KIOSK_H: "\n".join(h), KIOSK_CHARS: f"# {GEN}\n# Ký tự cần có trong phông con u8g2 (bdfconv), dòng dưới:\n{chars}\n"}


# ---------------- foods: file cho POST /admin/foods/import ----------------

def foods_files(foods, meta):
    by_label = {}
    for f in foods:
        if f["name"]:
            by_label.setdefault(f["label"], {})[f["lang"]] = {
                "name": f["name"], "description": f["description"] or None,
                "ingredients": [x.strip() for x in f["ingredients"].split(";") if x.strip()],
                "reviewed": f["reviewed"] == "1",
            }
    items = []
    for m in meta:
        items.append({
            "label": m["label"], "region": m["region"] or None, "vegetarian": m["vegetarian"] or None,
            "allergens": [a.strip() for a in m["allergens"].split(";") if a.strip()],
            "translations": by_label.get(m["label"], {}),
        })
    return {FOODS_JSON: json.dumps(items, ensure_ascii=False, indent=2) + "\n"}


# ---------------- kiểm tra ----------------

def check(rows, foods, meta, outputs):
    errors, warnings = [], []
    seen = {}
    allergen_codes = {r["key"][len("allergen_"):] for r in rows if r["key"].startswith("allergen_")}
    for r in rows:
        if not is_text(r):
            continue
        where = f"ui.tsv:{r['_line']} {r['key']}"
        if r["key"] in seen:
            errors.append(f"{where}: trùng key với dòng {seen[r['key']]}")
        seen[r["key"]] = r["_line"]
        if not r["vi"]:
            errors.append(f"{where}: thiếu vi")
            continue
        for lang in LANGS:
            if r["max_len"] and r[lang] and width(r[lang]) > int(r["max_len"]):
                errors.append(f"{where}: {lang} dài {width(r[lang])} > max_len {r['max_len']}: {r[lang]!r}")
            if lang != "vi" and r[lang] and sorted(PLACEHOLDER.findall(r[lang])) != sorted(PLACEHOLDER.findall(r["vi"])):
                errors.append(f"{where}: ký hiệu giữ chỗ {lang} {PLACEHOLDER.findall(r[lang])} khác vi {PLACEHOLDER.findall(r['vi'])}")
        if translatable(r):
            missing = [lang for lang in ("en", "ja") if not r[lang]]
            if missing:
                warnings.append(f"{where}: thiếu {', '.join(missing)} (đang lùi về vi)")
    labels = {f["label"] for f in foods}
    for f in foods:
        if f["lang"] not in LANGS:
            errors.append(f"foods.tsv:{f['_line']}: lang lạ {f['lang']!r}")
    for label in labels:
        if not any(f["label"] == label and f["lang"] == "vi" and f["name"] for f in foods):
            errors.append(f"foods.tsv: món {label} thiếu tên vi")
    for m in meta:
        where = f"foods_meta.tsv:{m['_line']} {m['label']}"
        if m["label"] not in labels:
            errors.append(f"{where}: không có trong foods.tsv")
        if m["region"] not in REGIONS:
            errors.append(f"{where}: region {m['region']!r} không thuộc {sorted(REGIONS - {''})}")
        if m["vegetarian"] not in VEGETARIAN:
            errors.append(f"{where}: vegetarian {m['vegetarian']!r} không thuộc {sorted(VEGETARIAN - {''})}")
        bad = [a for a in m["allergens"].split(";") if a.strip() and a.strip() not in allergen_codes]
        if bad:
            errors.append(f"{where}: mã dị ứng lạ {bad} (có: {sorted(allergen_codes)})")
    if {m["label"] for m in meta} != labels:
        errors.append(f"foods_meta.tsv thiếu món: {sorted(labels - {m['label'] for m in meta})}")
    missing_food = sum(1 for f in foods if f["lang"] != "vi" and not f["name"])
    if missing_food:
        warnings.append(f"foods.tsv: {missing_food} dòng en/ja chưa có tên (đang lùi về vi)")
    unreviewed = sum(1 for r in rows if is_text(r) and translatable(r) and r["ja"] and r["ja_reviewed"] != "1")
    if unreviewed:
        warnings.append(f"ui.tsv: {unreviewed} chuỗi JA chưa duyệt (ja_reviewed=0)")

    # file sinh ra phải khớp TSV. File app chỉ kiểm khi đã áp (có dòng FILE SINH TỰ ĐỘNG): máy A tự áp lúc dùng bản dịch.
    for path, content in outputs.items():
        full = os.path.join(ROOT, path)
        old = open(full, encoding="utf-8").read() if os.path.exists(full) else None
        if path.startswith(APP_RES) and (old is None or GEN not in old):
            if "/values/" in path and old is not None and old != content.replace(GEN_XML, "", 1):
                warnings.append(f"{path}: chưa áp và khác ui.tsv (có chuỗi thêm/sửa trong app mà chưa đưa vào ui.tsv?)")
            continue
        if old != content:
            errors.append(f"{path}: cũ hơn i18n/*.tsv, chạy: python3 scripts/i18n_build.py")
    return errors, warnings


def main():
    # Console Windows mặc định cp1252: in "CẢNH BÁO" sẽ văng UnicodeEncodeError và thoát 1 dù không có lỗi.
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--targets", default="app,web,kiosk,foods")
    ap.add_argument("--root", help="ghi đầu ra dưới thư mục này thay cho repo")
    ap.add_argument("-v", "--verbose", action="store_true", help="in từng cảnh báo")
    args = ap.parse_args()

    rows, foods, meta = read_tsv("ui.tsv"), read_tsv("foods.tsv"), read_tsv("foods_meta.tsv")
    builders = {"app": lambda: app_files(rows), "web": lambda: web_files(rows),
                "kiosk": lambda: kiosk_files(rows, foods), "foods": lambda: foods_files(foods, meta)}
    targets = [t for t in args.targets.split(",") if t]
    unknown = set(targets) - set(builders)
    if unknown:
        sys.exit(f"--targets lạ: {sorted(unknown)} (có: {', '.join(builders)})")
    outputs = {}
    for t in targets:
        outputs.update(builders[t]())

    if args.check:
        errors, warnings = check(rows, foods, meta, outputs)
        for w in warnings if args.verbose else warnings[-2:]:
            print("CẢNH BÁO", w)
        if not args.verbose and len(warnings) > 2:
            print(f"... cộng {len(warnings) - 2} cảnh báo nữa (thêm -v để xem hết)")
        for e in errors:
            print("LỖI", e)
        print(f"i18n: {len(errors)} lỗi, {len(warnings)} cảnh báo")
        sys.exit(1 if errors else 0)

    base = args.root or ROOT
    for path, content in outputs.items():
        full = os.path.join(base, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, "w", encoding="utf-8", newline="\n") as f:
            f.write(content)
    print(f"đã sinh {len(outputs)} file vào {base}")


if __name__ == "__main__":
    main()
