FROM python:3.12-slim
WORKDIR /app
ENV PYTHONUNBUFFERED=1 PYTHONDONTWRITEBYTECODE=1
COPY requirements.txt .
# opencv bản headless: container không có màn hình, bản thường đòi thêm libGL
RUN sed 's/^opencv-python/opencv-python-headless/' requirements.txt > /tmp/req.txt \
 && pip install --no-cache-dir -r /tmp/req.txt
# cần model/food30.onnx (không có trên GitHub) trong thư mục này trước khi build
COPY . .
USER nobody
EXPOSE 8001
CMD ["python", "server.py"]
