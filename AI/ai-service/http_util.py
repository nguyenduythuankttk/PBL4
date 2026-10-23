"""HTTP server dùng chung cho server.py và demo_web.py: báo lỗi ngay khi cổng đã có chương trình khác nghe.

Vì sao cần: ThreadingHTTPServer bật SO_REUSEADDR. Trên Windows cờ này cho 2 chương trình cùng nghe 1 cổng
mà không báo lỗi, request rơi vào chương trình chạy trước (đã gặp: 2 bản demo_web.py cùng ở cổng 8002,
web đọc nhầm bản cũ đang mất tín hiệu ESP32).
"""
import errno
import os
import socket
import sys
from http.server import ThreadingHTTPServer


class ExclusiveHTTPServer(ThreadingHTTPServer):
    if os.name == "nt":
        allow_reuse_address = False

        def server_bind(self):
            # giữ cổng độc quyền: có chương trình nghe trước thì bind lỗi, chương trình chạy sau cũng không chen vào được
            self.socket.setsockopt(socket.SOL_SOCKET, socket.SO_EXCLUSIVEADDRUSE, 1)
            super().server_bind()


def bind_or_exit(host, port, handler, name):
    """Mở cổng; cổng đang bị dùng thì in hướng dẫn rồi thoát (gọi trước khi nạp model / mở camera)."""
    try:
        return ExclusiveHTTPServer((host, port), handler)
    except OSError as e:
        if e.errno not in (errno.EADDRINUSE, errno.EACCES) and getattr(e, "winerror", None) not in (10048, 10013):
            raise
        sys.exit(f"Cổng {port} đang có chương trình khác dùng (có thể là {name} chạy từ trước, "
                 f"ví dụ trong cửa sổ 'PBL4 ...'). Tắt chương trình đó (Ctrl+C) rồi chạy lại.\n"
                 f"Xem chương trình nào giữ cổng: netstat -ano | findstr :{port}")
