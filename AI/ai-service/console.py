"""In tiếng Việt an toàn khi output bị chuyển hướng ra file / pipe trên Windows.

Chạy trong cửa sổ PowerShell thì print tiếng Việt bình thường. Nhưng khi chuyển hướng
(`python demo_web.py > log.txt`, script khởi động ghi log, chạy trong CI), Python dùng bảng mã
cp1252 và `print("[CHỐT] Bún bò Huế")` ném UnicodeEncodeError. Lỗi đó xảy ra ngay trong vòng lặp
nhận diện của demo_web.py nên luồng nhận diện dừng hẳn ở lần chốt món đầu tiên.
"""
import sys


def use_utf8_output():
    """Gọi đầu tiên trong main() của mỗi chương trình chạy được (demo_web.py, main.py, server.py)."""
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding="utf-8", errors="replace")
        except AttributeError:  # stream đã bị thay bằng đối tượng khác (vd lúc chạy test)
            pass
