"""Cấu hình AI service. Chỉnh thông số ở đây, không sửa trong code."""
import os
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
MODEL_DIR = BASE_DIR / "model"

# Nguồn video: "0" = webcam laptop; ESP32-CAM: "http://<IP>:81/stream"
SOURCE = "0"

# Logic chốt (chỉnh lại sau khi thử thật)
CONF_THRESHOLD = 0.6   # confidence dưới mức này = "không nhận diện được" (Go: AI_MIN_CONFIDENCE, model_info.json cùng số)
CONFIRM_FRAMES = 6     # cùng 1 món vượt ngưỡng 6 lần đoán liên tiếp thì chốt (kết quả = trung bình 6 khung)
RESET_FRAMES = 5       # dưới ngưỡng bao nhiêu lần liên tiếp thì coi như món đã được nhấc ra
INFER_FPS = 4          # số lần chạy model mỗi giây

# Gửi món đã chốt sang backend Go (reporter.py). Đọc từ biến môi trường, KHÔNG ghi key vào file này:
#   PBL4_DEVICE_KEY = device key lấy ở web admin, mục "Thiết bị ESP" (trống = không gửi)
GO_URL = os.environ.get("PBL4_GO_URL", "http://localhost:8080")
DEVICE_KEY = os.environ.get("PBL4_DEVICE_KEY", "")
