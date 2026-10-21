"""Cấu hình AI service. Chỉnh thông số ở đây, không sửa trong code."""
from pathlib import Path

BASE_DIR = Path(__file__).resolve().parent
MODEL_DIR = BASE_DIR / "model"

# Nguồn video: "0" = webcam laptop; ESP32-CAM: "http://<IP>:81/stream"
SOURCE = "0"

# Logic chốt (chỉnh lại sau khi thử thật)
CONF_THRESHOLD = 0.6   # confidence dưới mức này = "không nhận diện được"
CONFIRM_FRAMES = 5     # cùng 1 món vượt ngưỡng bao nhiêu lần đoán liên tiếp thì chốt
RESET_FRAMES = 5       # dưới ngưỡng bao nhiêu lần liên tiếp thì coi như món đã được nhấc ra
INFER_FPS = 4          # số lần chạy model mỗi giây
