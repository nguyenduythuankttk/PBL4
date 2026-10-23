"""Test riêng phần AI bằng ảnh in: chụp ảnh qua ESP32 rồi chấm điểm offline.

Các bước:
  1. python capture_eval.py template
       tạo field_test/prints.csv (print_id, label, source). Sửa cho khớp các ảnh đã in.
  2. python capture_eval.py capture --ip 10.237.57.168 --cond sang_thang
       từng ảnh in: đặt vào khung, Enter để chụp -> field_test/images/<print_id>__<cond>.jpg
       chạy lại với --cond khác (vd toi_nghieng) cho điều kiện khác; ảnh đã chụp thì bỏ qua.
  3. python capture_eval.py eval
       chấm điểm -> field_test/report/report.html (mở bằng trình duyệt) + predictions.csv

Lưu ý phương pháp:
  - Ảnh in lấy từ tập TEST của 30VNFoods hoặc ảnh mới; ảnh có trong tập train cho kết quả cao giả.
  - Chỉ chụp lại khi ảnh hỏng (mờ, lệch khung), KHÔNG chụp lại vì model đoán sai.
  - Lúc chụp script không hiện kết quả nhận diện, để người chụp không bị ảnh hưởng.
"""
import argparse
import csv
import datetime as dt
import hashlib
import html
import json
import math
import os
import re
import sys
from collections import defaultdict
from pathlib import Path
from statistics import mean

import cv2
import numpy as np
import requests

import config
from labels_map import to_dish_code

FIELD_DIR = config.BASE_DIR / "field_test"
NONE = "none"          # nhãn của ảnh không phải món ăn
THRESHOLDS = [0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9]
DARK_MEAN = 40         # độ sáng trung bình dưới mức này: cảnh báo TỐI (chỉnh sau khi thử thật)
BLUR_VAR = 10          # độ nét (phương sai Laplacian) dưới mức này: cảnh báo MỜ. Ảnh ESP32 nhận đúng 95% đo được ~19
SAFE_NAME = re.compile(r"[A-Za-z0-9_-]+")  # print_id và tên điều kiện nằm trong tên file


# ----------------------------------------------------------------------------- dữ liệu chung

def dish_names():
    """Mã món -> tên tiếng Việt, theo đúng thứ tự lớp của model (labels.json)."""
    from demo_web import VI_NAMES  # dùng chung bảng tên có dấu với trang demo

    labels = json.loads((config.MODEL_DIR / "labels.json").read_text(encoding="utf-8"))
    return {to_dish_code(x["label"]): VI_NAMES.get(x["label"], x["label"])
            for x in sorted(labels, key=lambda x: x["index"])}


def load_prints(path, names):
    """Đọc danh sách ảnh in, báo lỗi rõ dòng nào sai (mã món sai là kết quả sai cả bảng)."""
    if not path.exists():
        sys.exit(f"Chưa có {path}. Chạy trước: python capture_eval.py template")
    prints = {}
    with open(path, encoding="utf-8-sig", newline="") as f:
        for line, row in enumerate(csv.DictReader(f), 2):
            pid, label = (row.get("print_id") or "").strip(), (row.get("label") or "").strip()
            if not SAFE_NAME.fullmatch(pid):
                sys.exit(f"{path} dòng {line}: print_id '{pid}' chỉ được gồm chữ không dấu, số, - và _")
            if label != NONE and label not in names:
                sys.exit(f"{path} dòng {line}: label '{label}' không phải mã món (xem: python labels_map.py) hoặc '{NONE}'")
            if pid in prints:
                sys.exit(f"{path} dòng {line}: trùng print_id '{pid}'")
            prints[pid] = {"label": label, "source": (row.get("source") or "").strip()}
    return prints


def wilson(p, n, z=1.96):
    """Khoảng tin cậy 95% cho tỉ lệ p trên n mẫu (Wilson: đúng hơn công thức thường khi n nhỏ hoặc p gần 0/1)."""
    if not n or p != p:  # p != p: p là NaN
        return float("nan"), float("nan")
    center = p + z * z / (2 * n)
    spread = z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n))
    return (center - spread) / (1 + z * z / n), (center + spread) / (1 + z * z / n)


def ratio(k, n):
    return k / n if n else float("nan")


def pct(x):
    return "—" if x is None or x != x else f"{x * 100:.1f}%"


# ----------------------------------------------------------------------------- 1. template

def cmd_template(args, names):
    if args.list.exists() and not args.force:
        sys.exit(f"{args.list} đã có. Thêm --force nếu muốn ghi đè.")
    args.list.parent.mkdir(parents=True, exist_ok=True)
    with open(args.list, "w", encoding="utf-8-sig", newline="") as f:  # utf-8-sig: Excel đọc đúng tiếng Việt
        w = csv.writer(f)
        w.writerow(["print_id", "label", "source"])
        for code in names:
            for i in range(1, args.per_class + 1):
                w.writerow([f"{code}-{i:02d}", code, ""])
        for i in range(1, args.negatives + 1):
            w.writerow([f"{NONE}-{i:02d}", NONE, ""])
    total = len(names) * args.per_class + args.negatives
    print(f"Đã tạo {args.list} ({total} ảnh in). Điền cột source (ảnh lấy từ đâu), xoá dòng không in.")


# ----------------------------------------------------------------------------- 2. capture

def grab(url, warmup):
    """Lấy 1 ảnh JPEG từ ESP32 (/capture). Bỏ vài ảnh đầu vì camera có thể còn giữ khung cũ trong bộ đệm."""
    for _ in range(warmup):
        requests.get(url, timeout=10)
    r = requests.get(url, timeout=10)
    r.raise_for_status()
    frame = cv2.imdecode(np.frombuffer(r.content, np.uint8), cv2.IMREAD_COLOR)
    if frame is None:
        raise ValueError("ESP32 không trả về ảnh JPEG")
    return r.content, frame


def quality(frame):
    """Độ sáng, độ nét của vùng model nhìn: ô vuông giữa, cạnh = 87,5% cạnh ngắn (224/256)."""
    gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
    h, w = gray.shape
    s = int(min(h, w) * 0.875)
    x, y = (w - s) // 2, (h - s) // 2
    roi = gray[y:y + s, x:x + s]
    return float(roi.mean()), float(cv2.Laplacian(roi, cv2.CV_64F).var()), (x, y, s)


def cmd_capture(args, names):
    if not SAFE_NAME.fullmatch(args.cond):
        sys.exit("--cond chỉ gồm chữ không dấu, số, - và _ (vd sang_thang, toi_nghieng)")
    prints = load_prints(args.list, names)
    args.images.mkdir(parents=True, exist_ok=True)
    url = f"http://{args.ip}/capture"
    todo = [pid for pid in prints if not (args.images / f"{pid}__{args.cond}.jpg").exists()]
    print(f"Điều kiện '{args.cond}': còn {len(todo)}/{len(prints)} ảnh in chưa chụp. Lấy ảnh từ {url}")

    log_path = args.images / "captures.csv"
    new_log = not log_path.exists()
    with open(log_path, "a", encoding="utf-8-sig", newline="") as log:
        writer = csv.writer(log)
        if new_log:
            writer.writerow(["time", "file", "print_id", "label", "cond", "width", "height", "brightness", "sharpness"])
        for i, pid in enumerate(todo, 1):
            label = prints[pid]["label"]
            shown = names.get(label, "không phải món ăn")
            while True:
                key = input(f"[{i}/{len(todo)}] Đặt {pid} ({shown}) vào khung. "
                            "Enter = chụp, s = bỏ qua, q = thoát: ").strip().lower()
                if key == "q":
                    return
                if key == "s":
                    break
                try:
                    jpg, frame = grab(url, args.warmup)
                except (requests.RequestException, ValueError) as e:
                    print(f"  Không lấy được ảnh: {e}")
                    continue
                bright, sharp, (x, y, s) = quality(frame)
                warn = (" | TỐI" if bright < DARK_MEAN else "") + (" | CÓ THỂ MỜ" if sharp < BLUR_VAR else "")
                if args.show:  # chỉ hiện ảnh + khung model nhìn, không hiện kết quả nhận diện
                    view = frame.copy()
                    cv2.rectangle(view, (x, y), (x + s, y + s), (255, 255, 255), 2)
                    cv2.imshow("capture_eval", view)
                    cv2.waitKey(1)
                h, w = frame.shape[:2]
                ans = input(f"  {w}x{h}, sáng {bright:.0f}, nét {sharp:.0f}{warn}. "
                            "Enter = lưu, r = chụp lại (chỉ khi ảnh hỏng): ").strip().lower()
                if ans == "r":
                    continue
                path = args.images / f"{pid}__{args.cond}.jpg"
                path.write_bytes(jpg)  # lưu nguyên JPEG camera gửi, không nén lại
                writer.writerow([dt.datetime.now().isoformat(timespec="seconds"), path.name, pid, label,
                                 args.cond, w, h, round(bright, 1), round(sharp, 1)])
                log.flush()
                break
    if args.show:
        cv2.destroyAllWindows()
    print("Xong điều kiện này. Chụp điều kiện khác: chạy lại với --cond khác.")


# ----------------------------------------------------------------------------- 3. eval

def predict_all(files, prints):
    """Chạy model trên từng ảnh đã chụp, dùng đúng Preprocessor + Classifier của AI service."""
    from classifier import Classifier
    from preprocess import Preprocessor

    prep = Preprocessor(config.MODEL_DIR / "preprocess.json")
    clf = Classifier(config.MODEL_DIR)
    rows, skipped = [], []
    for f in files:
        pid, _, cond = f.stem.partition("__")
        frame = cv2.imdecode(np.fromfile(str(f), np.uint8), cv2.IMREAD_COLOR)  # đọc được cả đường dẫn có dấu
        if pid not in prints or frame is None:
            skipped.append(f.name)
            continue
        top = [(to_dish_code(lb), c) for lb, c in clf.predict(prep(frame), topk=5)]
        truth = prints[pid]["label"]
        rows.append({"file": f, "print_id": pid, "cond": cond or "-", "truth": truth, "pred": top[0][0],
                     "conf": top[0][1], "top5": [c for c, _ in top], "correct": top[0][0] == truth})
    return rows, skipped


def metrics(rows, names):
    food = [r for r in rows if r["truth"] != NONE]
    neg = [r for r in rows if r["truth"] == NONE]
    n = len(food)
    m = {"n_img": n, "n_neg": len(neg), "food": food, "neg": neg}
    m["top1"] = ratio(sum(r["correct"] for r in food), n)
    m["top5"] = ratio(sum(r["truth"] in r["top5"] for r in food), n)
    m["ci_img"] = wilson(m["top1"], n)

    # Nhiều lần chụp cùng 1 ảnh in không phải mẫu độc lập -> tính thêm theo ảnh in (n = số ảnh in, thận trọng hơn)
    by_print = defaultdict(list)
    for r in food:
        by_print[r["print_id"]].append(r["correct"])
    m["n_print"] = len(by_print)
    m["top1_print"] = mean(mean(v) for v in by_print.values()) if by_print else float("nan")
    m["ci_print"] = wilson(m["top1_print"], m["n_print"])

    # Từng món: precision = đoán "X" thì đúng bao nhiêu; recall = ảnh X thật thì bắt được bao nhiêu
    m["per_class"] = []
    for code, name in names.items():
        support = sum(r["truth"] == code for r in food)
        predicted = sum(r["pred"] == code for r in food)
        tp = sum(r["truth"] == code and r["pred"] == code for r in food)
        p, rc = (tp / predicted if predicted else None), (tp / support if support else None)
        f1 = 2 * p * rc / (p + rc) if p and rc else (0.0 if support else None)
        m["per_class"].append({"code": code, "name": name, "support": support, "tp": tp,
                               "precision": p, "recall": rc, "f1": f1})
    f1s = [c["f1"] for c in m["per_class"] if c["support"]]
    m["macro_f1"] = mean(f1s) if f1s else float("nan")

    # Ma trận nhầm lẫn: hàng = món thật, cột = món đoán (top-1, chưa áp ngưỡng)
    codes = list(names)
    cm = np.zeros((len(codes), len(codes)), int)
    for r in food:
        cm[codes.index(r["truth"]), codes.index(r["pred"])] += 1
    m["cm"] = cm
    m["pairs"] = sorted(((int(cm[i, j]), codes[i], codes[j]) for i in range(len(codes))
                         for j in range(len(codes)) if i != j and cm[i, j]), reverse=True)[:10]

    # Bảng ngưỡng: confidence < ngưỡng thì hệ thống coi là "không nhận diện được"
    m["thresholds"] = []
    for t in sorted(set(THRESHOLDS) | {config.CONF_THRESHOLD}):  # luôn có dòng của ngưỡng đang dùng
        kept = [r for r in food if r["conf"] >= t]
        m["thresholds"].append({
            "t": t,
            "coverage": ratio(len(kept), n),                                    # % ảnh món ăn được giữ lại
            "acc_kept": ratio(sum(r["correct"] for r in kept), len(kept)),       # đúng bao nhiêu trong số giữ
            "correct_all": ratio(sum(r["correct"] for r in kept), n),            # đúng và vượt ngưỡng / tất cả
            "neg_reject": ratio(sum(r["conf"] < t for r in neg), len(neg)),      # % ảnh không phải món bị từ chối
        })

    # Theo điều kiện chụp (sáng/tối, thẳng/nghiêng...)
    by_cond = defaultdict(list)
    for r in food:
        by_cond[r["cond"]].append(r["correct"])
    m["by_cond"] = [(c, len(v), ratio(sum(v), len(v)), wilson(ratio(sum(v), len(v)), len(v)))
                    for c, v in sorted(by_cond.items())]
    return m


def model_hash():
    h = hashlib.sha256()
    with open(config.MODEL_DIR / "food30.onnx", "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()[:12]


def summary_text(m, names, mhash):
    at = next(t for t in m["thresholds"] if abs(t["t"] - config.CONF_THRESHOLD) < 1e-9)
    f1 = "—" if m["macro_f1"] != m["macro_f1"] else f"{m['macro_f1']:.3f}"
    lines = [
        f"Model food30.onnx (sha256 {mhash}), ngưỡng hiện tại {config.CONF_THRESHOLD}",
        f"Ảnh món ăn: {m['n_img']} ảnh từ {m['n_print']} ảnh in | ảnh không phải món ăn: {m['n_neg']}",
        f"Top-1: {pct(m['top1'])} (95%: {pct(m['ci_img'][0])}–{pct(m['ci_img'][1])}, n = {m['n_img']} ảnh)",
        f"Top-1 theo ảnh in: {pct(m['top1_print'])} (95%: {pct(m['ci_print'][0])}–{pct(m['ci_print'][1])}, "
        f"n = {m['n_print']} ảnh in)",
        f"Top-5: {pct(m['top5'])} | Macro-F1: {f1}",
        f"Ở ngưỡng {config.CONF_THRESHOLD}: giữ {pct(at['coverage'])} ảnh món ăn, đúng {pct(at['acc_kept'])} "
        f"trong số giữ; từ chối {pct(at['neg_reject'])} ảnh không phải món ăn",
    ]
    if m["pairs"]:
        lines.append("Cặp nhầm nhiều nhất (thật → đoán): " + "; ".join(
            f"{names[a]} → {names[b]} ({k})" for k, a, b in m["pairs"][:5]))
    return "\n".join(lines)


def render_html(m, names, summary, report_dir):
    """Báo cáo 1 file HTML: tóm tắt, bảng ngưỡng, theo điều kiện, từng món, ma trận nhầm lẫn, ảnh đoán sai."""
    esc = html.escape

    def table(head, body):
        return ("<table><tr>" + "".join(f"<th>{esc(h)}</th>" for h in head) + "</tr>"
                + "".join("<tr>" + "".join(f"<td{a}>{v}</td>" for v, a in row) + "</tr>" for row in body)
                + "</table>")

    def shade(x, good=True):  # tô màu ô tỉ lệ: đỏ (thấp) -> xanh (cao)
        if x is None or x != x:
            return ""
        x = x if good else 1 - x
        return f' style="background:hsl({int(x * 120)},70%,85%)"'

    thr = table(["Ngưỡng", "Giữ lại (ảnh món ăn)", "Đúng trong số giữ", "Đúng và vượt ngưỡng / tất cả",
                 "Từ chối ảnh không phải món ăn"],
                [[(f"<b>{t['t']}</b>" if abs(t["t"] - config.CONF_THRESHOLD) < 1e-9 else t["t"], ""),
                  (pct(t["coverage"]), ""), (pct(t["acc_kept"]), shade(t["acc_kept"])),
                  (pct(t["correct_all"]), ""), (pct(t["neg_reject"]), shade(t["neg_reject"]))]
                 for t in m["thresholds"]])
    cond = table(["Điều kiện", "Số ảnh", "Top-1", "Khoảng tin cậy 95%"],
                 [[(esc(c), ""), (k, ""), (pct(p), shade(p)), (f"{pct(ci[0])}–{pct(ci[1])}", "")]
                  for c, k, p, ci in m["by_cond"]])
    per = sorted((c for c in m["per_class"] if c["support"]), key=lambda c: (c["recall"], c["name"]))
    cls = table(["Món", "Mã", "Số ảnh", "Đúng", "Precision", "Recall", "F1"],
                [[(esc(c["name"]), ""), (c["code"], ""), (c["support"], ""), (c["tp"], ""),
                  (pct(c["precision"]), shade(c["precision"])), (pct(c["recall"]), shade(c["recall"])),
                  ("—" if c["f1"] is None else f"{c['f1']:.2f}", shade(c["f1"]))] for c in per])

    codes, cm = list(names), m["cm"]
    cm_rows = []
    for i, code in enumerate(codes):
        total = cm[i].sum()
        if not total:
            continue
        cells = [(f"{esc(names[code])} ({total})", ' class="rowhead"')]
        for j in range(len(codes)):
            v = cm[i, j]
            share = v / total
            color = f"hsla({120 if i == j else 0},70%,45%,{share:.2f})" if v else "transparent"
            cells.append((v or "", f' style="background:{color}" title="{esc(names[code])} → {esc(names[codes[j]])}: {v}"'))
        cm_rows.append(cells)
    cm_html = ("<table class='cm'><tr><th>thật \\ đoán</th>"
               + "".join(f"<th class='vert'><span>{esc(names[c])}</span></th>" for c in codes) + "</tr>"
               + "".join("<tr>" + "".join(f"<td{a}>{v}</td>" for v, a in row) + "</tr>" for row in cm_rows)
               + "</table>")

    def src(path):  # đường dẫn ảnh tính từ thư mục báo cáo; khác ổ đĩa thì dùng đường dẫn tuyệt đối
        try:
            return Path(os.path.relpath(path, report_dir)).as_posix()
        except ValueError:
            return path.resolve().as_uri()

    wrong = [r for r in m["food"] if not r["correct"]] + [r for r in m["neg"] if r["conf"] >= config.CONF_THRESHOLD]
    gallery = "".join(
        f"<figure><img src='{esc(src(r['file']))}' loading='lazy'>"
        f"<figcaption>{esc(r['file'].name)}<br>thật: {esc(names.get(r['truth'], 'không phải món ăn'))}<br>"
        f"đoán: {esc(names[r['pred']])} {pct(r['conf'])}</figcaption></figure>" for r in wrong)

    return f"""<!doctype html><html lang="vi"><head><meta charset="utf-8"><title>Test AI bằng ảnh in</title>
<style>
body{{font-family:Arial,sans-serif;margin:24px;color:#1b1b1b}} h1{{color:#1f6f5c}} h2{{color:#1f6f5c;margin-top:32px}}
pre{{background:#f4f7f6;padding:12px;white-space:pre-wrap}} table{{border-collapse:collapse;margin:8px 0}}
th,td{{border:1px solid #ccc;padding:4px 8px;text-align:center;font-size:13px}} th{{background:#1f6f5c;color:#fff}}
.cm td{{min-width:18px;padding:2px}} .cm .rowhead{{text-align:left;white-space:nowrap}}
.vert{{height:110px;vertical-align:bottom}} .vert span{{writing-mode:vertical-rl;transform:rotate(180deg)}}
figure{{display:inline-block;margin:6px;width:170px;font-size:12px;vertical-align:top}} img{{width:170px}}
</style></head><body>
<h1>Test riêng phần AI bằng ảnh in</h1><p>Tạo lúc {dt.datetime.now():%d/%m/%Y %H:%M}</p>
<pre>{esc(summary)}</pre>
<h2>Bảng ngưỡng</h2>{thr}
<h2>Theo điều kiện chụp</h2>{cond}
<h2>Từng món (yếu nhất ở trên)</h2>{cls}
<h2>Ma trận nhầm lẫn (hàng = món thật, cột = món đoán; xanh = đúng, đỏ = nhầm)</h2>{cm_html}
<h2>Ảnh đoán sai và ảnh không phải món ăn bị nhận nhầm ({len(wrong)})</h2>{gallery or "<p>Không có.</p>"}
</body></html>"""


def cmd_eval(args, names):
    prints = load_prints(args.list, names)
    files = sorted(args.images.glob("*.jpg"))
    if not files:
        sys.exit(f"Không có ảnh .jpg trong {args.images}. Chạy chế độ capture trước.")
    rows, skipped = predict_all(files, prints)
    if skipped:
        print(f"Bỏ qua {len(skipped)} ảnh (print_id không có trong danh sách hoặc ảnh hỏng): {', '.join(skipped[:5])}")
    if not rows:
        sys.exit("Không còn ảnh nào để chấm.")
    m = metrics(rows, names)
    args.report.mkdir(parents=True, exist_ok=True)

    with open(args.report / "predictions.csv", "w", encoding="utf-8-sig", newline="") as f:
        w = csv.writer(f)
        w.writerow(["file", "print_id", "cond", "truth", "truth_name", "pred", "pred_name", "conf", "correct", "top5"])
        for r in rows:
            w.writerow([r["file"].name, r["print_id"], r["cond"], r["truth"], names.get(r["truth"], "không phải món ăn"),
                        r["pred"], names[r["pred"]], f"{r['conf']:.4f}", int(r["correct"]), " ".join(r["top5"])])

    summary = summary_text(m, names, model_hash())
    (args.report / "report.html").write_text(render_html(m, names, summary, args.report), encoding="utf-8")
    print(summary)
    print(f"\nBáo cáo: {args.report / 'report.html'}  |  Dữ liệu từng ảnh: {args.report / 'predictions.csv'}")


# ----------------------------------------------------------------------------- dòng lệnh

def main():
    for stream in (sys.stdout, sys.stderr):  # in tiếng Việt không lỗi khi output bị chuyển ra file
        if (stream.encoding or "").lower() != "utf-8":
            stream.reconfigure(encoding="utf-8", errors="replace")
    common = argparse.ArgumentParser(add_help=False)
    common.add_argument("--list", type=Path, default=FIELD_DIR / "prints.csv", help="danh sách ảnh in (CSV)")
    common.add_argument("--images", type=Path, default=FIELD_DIR / "images", help="thư mục ảnh chụp")

    ap = argparse.ArgumentParser(description="Test riêng phần AI bằng ảnh in: chụp qua ESP32, chấm điểm offline")
    sub = ap.add_subparsers(dest="cmd", required=True)
    t = sub.add_parser("template", parents=[common], help="tạo danh sách ảnh in mẫu")
    t.add_argument("--per-class", type=int, default=5, help="số ảnh in mỗi món (mặc định 5)")
    t.add_argument("--negatives", type=int, default=20, help="số ảnh không phải món ăn (mặc định 20)")
    t.add_argument("--force", action="store_true", help="ghi đè file đã có")
    c = sub.add_parser("capture", parents=[common], help="chụp từng ảnh in qua ESP32")
    c.add_argument("--ip", required=True, help="IP của ESP32 (xem Serial Monitor), có thể kèm cổng")
    c.add_argument("--cond", required=True, help="tên điều kiện chụp, vd sang_thang, toi_nghieng")
    c.add_argument("--warmup", type=int, default=1, help="số ảnh bỏ đi trước khi chụp (mặc định 1)")
    c.add_argument("--show", action="store_true", help="hiện ảnh vừa chụp kèm khung model nhìn")
    e = sub.add_parser("eval", parents=[common], help="chấm điểm các ảnh đã chụp")
    e.add_argument("--report", type=Path, default=FIELD_DIR / "report", help="thư mục ghi báo cáo")
    args = ap.parse_args()

    names = dish_names()
    {"template": cmd_template, "capture": cmd_capture, "eval": cmd_eval}[args.cmd](args, names)


if __name__ == "__main__":
    main()
