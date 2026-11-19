"""Sinh kiosk_fw/mon.h (ten 30 mon VI / EN / JA) tu i18n/foods.tsv tren origin/main cua repo (CHI DOC, git show).

Chay: python -I tao_bang_mon.py            (can git, repo o D:\\09062026\\Wang\\PBL4-repo)
      python -I tao_bang_mon.py <file.tsv> (doc file tsv co san)

- Cot foods.tsv: label | lang | name | description | ingredients | reviewed. Chi lay label + name.
- EN / JA trong foods.tsv con trong (cho D1 - Claude chat soan, nguoi dung duyet JA): de "" -> firmware hien ten VI.
  Rieng 3 mon cua ban giao dien da duyet (chuoi.h cu: bun_bo_hue, pho, banh_mi) giu CHUOI TAM cu, danh dau "tam, cho D1".
- Chu Nhat moi (ngoai katakana) phai co trong font: chay lai tao_font.py sau khi D1 xong.
"""
import os, subprocess, sys

GOC = os.path.dirname(os.path.abspath(__file__))
RA = os.path.join(GOC, "..", "kiosk_fw", "mon.h")
REPO = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".."))  # goc repo (Firmware/kiosk/cong-cu -> ../../..)
# Chuoi tam cua ban giao dien 17/11 (Claude Code soan, CHUA DUYET). Bi thay khi foods.tsv co en/ja.
TAM = {
    "bun_bo_hue": {"en": "Hue beef noodle soup", "ja": "ブンボーフエ"},
    "pho": {"en": "Pho", "ja": "フォー"},
    "banh_mi": {"en": "Banh mi", "ja": "バインミー"},
}
# 30 ma mon cua model (CLAUDE.md muc A.11) - kiem bang foods.tsv khop du
MA_30 = ("banh_beo banh_bot_loc banh_can banh_canh banh_chung banh_cuon banh_duc banh_gio banh_khot banh_mi banh_pia "
         "banh_tet banh_trang_nuong banh_xeo bun_bo_hue bun_dau_mam_tom bun_mam bun_rieu bun_thit_nuong ca_kho_to canh_chua "
         "cao_lau chao_long com_tam goi_cuon hu_tieu mi_quang nem_chua pho xoi_xeo").split()


def doc_tsv():
    if len(sys.argv) > 1:
        return open(sys.argv[1], encoding="utf-8").read()
    r = subprocess.run(["git", "-C", REPO, "show", "origin/main:i18n/foods.tsv"], capture_output=True)
    if r.returncode:
        sys.exit("git show loi: " + r.stderr.decode("utf-8", "replace"))
    return r.stdout.decode("utf-8")


def c_str(s):
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"') + '"'


def main():
    sys.stdout.reconfigure(encoding="utf-8")
    ten = {}
    dong = doc_tsv().splitlines()
    cot = dong[0].split("\t")
    i_lb, i_lang, i_name = cot.index("label"), cot.index("lang"), cot.index("name")
    for d in dong[1:]:
        if not d.strip():
            continue
        c = d.split("\t")
        ten.setdefault(c[i_lb], {})[c[i_lang]] = c[i_name].strip() if len(c) > i_name else ""
    thieu = [m for m in MA_30 if m not in ten]
    du = [m for m in ten if m not in MA_30]
    if thieu or du:
        print("CANH BAO: foods.tsv khong khop 30 ma model. Thieu:", thieu, "Thua:", du)
    so_tam = so_trong = 0
    with open(RA, "w", encoding="utf-8", newline="\n") as f:
        f.write("// FILE SINH TU DONG boi cong-cu/tao_bang_mon.py tu i18n/foods.tsv (origin/main) - khong sua tay.\n")
        f.write("// Thu tu VI, EN, JA. \"\" = chua co ban dich (cho D1) -> giao dien hien ten VI.\n")
        f.write("#pragma once\n\nstruct Mon {\n  const char *ma;  // label AI = ten file sticker /mon/<ma>.bin\n"
                "  const char *ten[3];\n};\n\nstatic const Mon MON[] = {\n")
        for m in sorted(ten):
            vi = ten[m].get("vi", "")
            en, ja = ten[m].get("en", ""), ten[m].get("ja", "")
            ghi = []
            for nn, v in (("en", en), ("ja", ja)):
                if not v and m in TAM:
                    ghi.append(f"{nn} tam (chua duyet), cho D1")
                    so_tam += 1
                elif not v:
                    ghi.append(f"{nn} cho D1")
                    so_trong += 1
            en = en or TAM.get(m, {}).get("en", "")
            ja = ja or TAM.get(m, {}).get("ja", "")
            f.write(f"    {{{c_str(m)}, {{{c_str(vi)}, {c_str(en)}, {c_str(ja)}}}}},")
            f.write(f"  // {'; '.join(ghi)}\n" if ghi else "\n")
        f.write("};\nstatic const int SO_MON = sizeof(MON) / sizeof(MON[0]);\n")
    print(f"Da ghi {os.path.abspath(RA)}: {len(ten)} mon, {so_tam} o dung chuoi tam, {so_trong} o trong (cho D1)")


if __name__ == "__main__":
    main()
