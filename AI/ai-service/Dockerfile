FROM python:3.12-slim
WORKDIR /app
ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1
COPY requirements.txt .
# opencv bản headless: container không có màn hình, bản thường đòi thêm libGL
RUN sed 's/^opencv-python/opencv-python-headless/' requirements.txt > /tmp/req.txt \
 && pip install --no-cache-dir -r /tmp/req.txt
# cần model/food30.onnx (không có trên GitHub) trong thư mục này trước khi build;
# train thêm món cần thêm model/backbone.onnx + model/head.npz (AI/tools/tach_model.py, hoặc tải từ GitHub Releases).
# Thiếu 2 file này thì service vẫn chạy như cũ, chỉ không train / đổi version được.
COPY . .
# /data = named volume ai_data (docker-compose.yml): tạo sẵn và giao cho nobody để volume mới lấy đúng quyền ghi.
# Lần đầu volume trống -> service tự tạo v1 từ model/ trong image.
RUN mkdir -p /data && chown nobody /data
ENV AI_DATA_DIR=/data
USER nobody
EXPOSE 8001
CMD ["python", "server.py"]
