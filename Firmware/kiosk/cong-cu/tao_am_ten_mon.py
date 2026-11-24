"""Tạo /am/<label>.wav tiếng Việt cho phân vùng LittleFS của kiosk.

Ví dụ: python tao_am_ten_mon.py i18n/foods.tsv <thu_muc_littlefs>
Thư viện: gTTS và imageio-ffmpeg. Chỉ bước tạo clip cần Internet.
"""

import argparse
import csv
import io
import subprocess
import wave
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import imageio_ffmpeg
from gtts import gTTS


def tao_clip(mon, output, ffmpeg):
    ma, ten = mon
    mp3 = io.BytesIO()
    gTTS(ten, lang="vi", timeout=15).write_to_fp(mp3)
    pcm = subprocess.run(
        [ffmpeg, "-hide_banner", "-loglevel", "error", "-f", "mp3", "-i", "pipe:0",
         "-af", "volume=0.55", "-ac", "1", "-ar", "16000", "-f", "s16le", "pipe:1"],
        input=mp3.getvalue(), capture_output=True, check=True,
    ).stdout
    if not pcm:
        raise ValueError(f"Clip trống: {ma}")
    with wave.open(str(output / f"{ma}.wav"), "wb") as clip:
        clip.setparams((1, 2, 16000, 0, "NONE", "not compressed"))
        clip.writeframes(pcm)
    return ma


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("foods_tsv", type=Path)
    parser.add_argument("littlefs", type=Path)
    args = parser.parse_args()
    with args.foods_tsv.open(encoding="utf-8-sig", newline="") as file:
        foods = [(row["label"], row["name"]) for row in csv.DictReader(file, delimiter="\t")
                 if row["lang"] == "vi"]
    if len(foods) != 30 or len(dict(foods)) != 30:
        parser.error("Cần đúng 30 nhãn món tiếng Việt khác nhau")
    output = args.littlefs / "am"
    output.mkdir(parents=True, exist_ok=True)
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    with ThreadPoolExecutor(max_workers=3) as workers:
        for label in workers.map(lambda food: tao_clip(food, output, ffmpeg), foods):
            print(label, flush=True)


if __name__ == "__main__":
    main()
