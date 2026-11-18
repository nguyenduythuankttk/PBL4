#!/usr/bin/env python3
"""
Bản nháp dịch máy cho i18n/ (đợt 4 mục 3, đợt 5 B4). Chỉ là BẢN NHÁP cho Claude chat (EN) và người dùng (JA) duyệt:
không bao giờ ghi vào ui.tsv / foods.tsv, không đọc foods_meta.tsv (miền, chay, MÃ DỊ ỨNG: tuyệt đối không dịch máy).

  export TRANSLATION_GOOGLE_API_KEY=...       khoá Google Cloud Translation; gửi bằng header, không in, không nằm trong URL
  python3 scripts/i18n_draft.py [--max-chars 20000] [--mymemory]

- Chỉ dịch ô en / ja đang TRỐNG, từ cột vi. ui.tsv: bỏ dòng cấu trúc (#, #!, trống) và dòng translatable="false";
  số nhiều: ten#one (vi trống) dịch từ vi của ten#other, chỉ sang en. foods.tsv: name, description, từng thành phần.
- Ký hiệu giữ chỗ (%1$s, %d, %%, {name}) che thành [[0]], [[1]]... trước khi gửi, gắn lại sau; dịch xong mà mất /
  thừa ký hiệu thì bỏ ô đó và in lý do.
- Ghi i18n/_nhap/may-dich-<ngày>-ui.tsv và may-dich-<ngày>-foods.tsv: cùng cột với file gốc + cột nguon
  (google | mymemory), chỉ những dòng có ô mới. Thư mục i18n/_nhap/ không commit (.gitignore).
- --max-chars: tổng ký tự gửi đi mỗi lần chạy (Google tính tiền theo ký tự); ô vượt hạn để lần sau.
- Thiếu khoá: in số ký tự sẽ gửi rồi thoát 0, không làm hỏng build. --mymemory: không có khoá thì dùng MyMemory
  miễn phí (chất lượng kém hơn, vd "bò" ra 子牛肉).
Chỉ dùng thư viện chuẩn. Không chạy trong CI; test bằng server giả: python3 scripts/test_i18n_draft.py
"""
import argparse
import datetime
import html
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

import i18n_build as b

GOOGLE_URL = "https://translation.googleapis.com/language/translate/v2"
MYMEMORY_URL = "https://api.mymemory.translated.net/get"
TOKEN = re.compile(r"\[\[(\d+)\]\]")
BATCH_TEXTS, BATCH_CHARS = 100, 4500  # mỗi request Google (giới hạn của Google: 128 câu)


def mask(s):
    """'Còn %1$d giây' -> ('Còn [[0]] giây', ['%1$d'])"""
    found, n = [], iter(range(1000))
    masked = b.PLACEHOLDER.sub(lambda m: found.append(m.group()) or f"[[{next(n)}]]", s)
    return masked, found


def unmask(s, found):
    """Gắn lại ký hiệu; thiếu / thừa / lặp số [[i]] -> None"""
    if sorted(int(i) for i in TOKEN.findall(s)) != list(range(len(found))):
        return None
    return TOKEN.sub(lambda m: found[int(m.group(1))], s)


def jobs_ui(rows):
    """[(dòng, cột, đích, [chữ vi])] cho các ô en / ja trống của ui.tsv"""
    other_vi = {b.plural(r)[0]: r["vi"] for r in rows if b.is_text(r) and b.plural(r)[1] == "other"}
    out = []
    for r in rows:
        if not b.is_text(r) or not b.translatable(r):
            continue
        base, form = b.plural(r)
        src = other_vi.get(base, "") if form == "one" else r["vi"]
        for lang in (("en",) if form == "one" else ("en", "ja")):
            if src and not r[lang]:
                out.append((r, lang, lang, [src]))
    return out


def jobs_foods(rows):
    """Ô trống của dòng en / ja trong foods.tsv: name, description, ingredients (dịch từng thành phần)"""
    vi = {r["label"]: r for r in rows if r["lang"] == "vi"}
    out = []
    for r in rows:
        src = vi.get(r["label"])
        if r["lang"] not in ("en", "ja") or not src:
            continue
        for col in ("name", "description"):
            if src[col] and not r[col]:
                out.append((r, col, r["lang"], [src[col]]))
        items = [x.strip() for x in src["ingredients"].split(";") if x.strip()]
        if items and not r["ingredients"]:
            out.append((r, "ingredients", r["lang"], items))
    return out


def google(texts, target, key):
    body = json.dumps({"q": texts, "source": "vi", "target": target, "format": "text"}).encode("utf-8")
    req = urllib.request.Request(GOOGLE_URL, data=body, method="POST", headers={
        "Content-Type": "application/json; charset=utf-8", "X-Goog-Api-Key": key})
    with urllib.request.urlopen(req, timeout=30) as r:
        return [t["translatedText"] for t in json.load(r)["data"]["translations"]]


def mymemory(texts, target, email):
    out = []
    for t in texts:
        if len(t.encode("utf-8")) > 500:  # giới hạn 1 câu của MyMemory
            out.append(None)
            continue
        q = {"q": t, "langpair": f"vi|{target}"}
        if email:
            q["de"] = email
        with urllib.request.urlopen(MYMEMORY_URL + "?" + urllib.parse.urlencode(q), timeout=30) as r:
            res = json.load(r)
        if res.get("responseStatus") != 200:
            raise RuntimeError(f"MyMemory: {res.get('responseDetails')}")
        out.append(html.unescape(res["responseData"]["translatedText"]))
    return out


def translate_all(jobs, max_chars, call, notes):
    """Dịch mọi câu (đã che ký hiệu) theo từng tiếng đích, dừng khi hết hạn ký tự. -> {(đích, chữ đã che): bản dịch}"""
    done, sent = {}, 0
    for target in ("en", "ja"):
        todo = list(dict.fromkeys(mask(t)[0] for _, _, tg, texts in jobs if tg == target for t in texts))
        batch = []
        for t in todo + [None]:
            if t is not None and sent + len(t) > max_chars:
                notes.append(f"hết hạn --max-chars {max_chars}: còn câu {target} chưa dịch, chạy lại lần sau")
                t = None
            if batch and (t is None or len(batch) == BATCH_TEXTS or sum(map(len, batch)) + len(t) > BATCH_CHARS):
                done.update(((target, s), d) for s, d in zip(batch, call(batch, target)))
                batch = []
            if t is None:
                break
            batch.append(t)
            sent += len(t)
    return done, sent


def fill(jobs, done, notes):
    """Ghi bản dịch vào dòng (bản sao); trả {id dòng: dòng mới}"""
    changed, missing = {}, 0
    for r, col, target, texts in jobs:
        parts = []
        for t in texts:
            masked, found = mask(t)
            got = done.get((target, masked))
            back = None if got is None else unmask(got, found)
            if got is not None and back is None:
                notes.append(f"bỏ {r.get('key') or r.get('label')} [{col}]: dịch xong lệch ký hiệu giữ chỗ {found}: {got!r}")
            parts.append(back)
        if None in parts:
            missing += got is None
            continue
        new = changed.setdefault(id(r), dict(r))
        new[col] = "; ".join(parts) if col == "ingredients" else parts[0]
    if missing:
        notes.append(f"{missing} ô chưa dịch (hết --max-chars, hoặc câu dài quá 500 byte với MyMemory)")
    return changed


def write(path, head, rows, changed, source):
    keep = [changed[id(r)] for r in rows if id(r) in changed]
    if not keep:
        return 0
    os.makedirs(os.path.dirname(path), exist_ok=True)
    lines = ["\t".join(head + ["nguon"])]
    for r in keep:
        lines.append("\t".join([r[h].replace("\n", "\\n").replace("\t", " ") for h in head] + [source]))
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")
    return len(keep)


def main():
    ap = argparse.ArgumentParser(description="Bản nháp dịch máy cho ô en / ja còn trống trong i18n/*.tsv")
    ap.add_argument("--max-chars", type=int, default=20000, help="tổng ký tự gửi đi mỗi lần chạy (mặc định 20000)")
    ap.add_argument("--mymemory", action="store_true", help="không có khoá Google thì dùng MyMemory (kém hơn)")
    args = ap.parse_args()

    files = {}
    for name, make in (("ui", jobs_ui), ("foods", jobs_foods)):
        rows = b.read_tsv(f"{name}.tsv")
        with open(os.path.join(b.ROOT, "i18n", f"{name}.tsv"), encoding="utf-8") as f:
            head = f.readline().rstrip("\n").split("\t")
        files[name] = (head, rows, make(rows))
    jobs = [j for _, _, js in files.values() for j in js]
    total = sum(len(mask(t)[0]) for _, _, _, texts in jobs for t in texts)
    print(f"{len(jobs)} ô en / ja trống cần dịch, khoảng {total} ký tự (hạn mỗi lần chạy: {args.max_chars}).")

    key = os.environ.get("TRANSLATION_GOOGLE_API_KEY", "").strip()
    if key:
        source, call = "google", lambda texts, target: google(texts, target, key)
    elif args.mymemory:
        email = os.environ.get("TRANSLATION_MYMEMORY_EMAIL", "").strip()
        source, call = "mymemory", lambda texts, target: mymemory(texts, target, email)
    else:
        print("Chưa đặt TRANSLATION_GOOGLE_API_KEY: không dịch gì (thêm --mymemory để dùng MyMemory miễn phí).")
        return 0

    notes = []
    try:
        done, sent = translate_all(jobs, args.max_chars, call, notes)
    except (urllib.error.URLError, RuntimeError, KeyError, ValueError) as e:
        detail = e.read(500).decode("utf-8", "replace") if isinstance(e, urllib.error.HTTPError) else ""
        sys.exit(f"{source} lỗi, chưa ghi file nháp: {e} {detail}".strip())
    day = datetime.date.today().isoformat()
    for name, (head, rows, js) in files.items():
        path = os.path.join(b.ROOT, "i18n", "_nhap", f"may-dich-{day}-{name}.tsv")
        n = write(path, head, rows, fill(js, done, notes), source)
        if n:
            print(f"Ghi {os.path.relpath(path, b.ROOT)}: {n} dòng")
    for n in dict.fromkeys(notes):
        print("chú ý:", n)
    print(f"Đã gửi {sent} ký tự cho {source}. File nháp chỉ để duyệt: chép ô đã duyệt sang i18n/*.tsv bằng tay.")
    return 0


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")  # console Windows (cp1252), như i18n_build.py
    sys.stderr.reconfigure(encoding="utf-8")
    sys.exit(main())
