#!/usr/bin/env bash
# Bien dich (+ nap neu co cong) firmware kiosk. Chay trong Git Bash:
#   CDC=cdc bash nap.sh COM7                 # kiosk_fw qua cong USB that (COM7) - cach dang dung tu 18/11
#   bash nap.sh COM6                         # kiosk_fw qua cong UART (COM6)
#   SK=../test/kiem_dang_cam CDC=cdc bash nap.sh COM7   # sketch khac (cung FQBN, cung bang phan vung)
#   bash nap.sh                              # chi bien dich
# FQBN: Flash 16MB, PSRAM OPI, PartitionScheme=custom (partitions.csv trong thu muc sketch).
# Sketch test KHONG co partitions.csv thi script tu chep tu kiosk_fw (giu nguyen bang phan vung tren flash).
set -e
CLI="/c/Program Files/Arduino IDE/resources/app/lib/backend/resources/arduino-cli.exe"
CFG='C:\Users\QUANG\.arduinoIDE\arduino-cli.yaml'
FQBN="esp32:esp32:esp32s3:FlashSize=16M,PSRAM=opi,PartitionScheme=custom,CDCOnBoot=${CDC:-default}${DBG:+,DebugLevel=$DBG}"
CC="$(cd "$(dirname "$0")" && pwd)"
GOC="$(cd "$CC/.." && pwd)"
S="$(cd "$CC/${SK:-../kiosk_fw}" && pwd)"
TEN="$(basename "$S")"
[ -f "$S/partitions.csv" ] || cp "$GOC/kiosk_fw/partitions.csv" "$S/partitions.csv"
BUILD="D:\\DevData\\build-fw-$TEN"
SW="$(cd "$S" && pwd -W)"
# -O2 thay -Os mac dinh cua core: LVGL ve nhanh hon (doi lai chuong trinh to hon). Arduino IDE khong co menu nay.
OPT=(--build-property "compiler.optimization_flags=-O2")
"$CLI" --config-file "$CFG" compile -b "$FQBN" "${OPT[@]}" --build-path "$BUILD" "$SW" > "$BUILD.log" 2>&1 || { grep -E "error" "$BUILD.log"; echo "BIEN DICH LOI"; exit 1; }
grep -E "Sketch uses|Global variables" "$BUILD.log"
if [ -n "$1" ]; then
  "$CLI" --config-file "$CFG" upload -b "$FQBN" -p "$1" --build-path "$BUILD" "$SW" 2>&1 | tail -1
fi
