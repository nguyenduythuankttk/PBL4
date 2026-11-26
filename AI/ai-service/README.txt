AI SERVICE — NHẬN DIỆN MÓN + TRAIN THÊM MÓN (cập nhật 26/11/2026)

!!! CẢNH BÁO BẢO MẬT !!!
AI service KHÔNG có xác thực. Các route /samples (thêm / XOÁ ảnh), /train, /models/<v>/activate (ĐỔI model) ai gọi được
cũng chạy. Vì vậy:
  - Máy demo (không Docker): chạy  python server.py --host 127.0.0.1   (scripts/start-demo.ps1 đã làm vậy).
  - Docker: docker-compose.yml chỉ mở cổng 127.0.0.1:8001; backend Go gọi qua mạng nội bộ http://ai:8001.
  - TUYỆT ĐỐI không mở cổng 8001 ra mạng ngoài / Internet. Web admin gọi qua Go (Go kiểm quyền admin rồi chuyển sang AI).

1. Chạy
  pip install -r requirements.txt
  python server.py --host 127.0.0.1             -> http://127.0.0.1:8001
  Route nhận diện (Go gọi): POST /predict, POST /frames/<device_id>, POST /frames/<device_id>/reset, GET /health.
  /predict và /frames trả thêm "threshold", "model_version" (ngưỡng "Chưa rõ" + version của model đang chạy).

2. Model 2 khúc (bắt buộc để train thêm món)
  ảnh -> backbone.onnx (2048 số, đóng băng) -> lớp cuối W, b (head.npz) -> xác suất từng món
  Tách 1 lần từ model/food30.onnx:
    pip install -r ../tools/requirements.txt
    python ../tools/tach_model.py --images <thư mục >= 20 ảnh>      (kiểm: sai số <= 1e-4, top-5 giống hệt)
  Không có backbone.onnx + head.npz -> service vẫn chạy food30.onnx như cũ, chỉ không train / đổi version.
  Các file model không có trên GitHub: lấy từ GitHub Releases (food30.onnx, backbone.onnx, head.npz, base_features.npz).

3. Dữ liệu train thêm món: thư mục AI_DATA_DIR (máy Wang: AI/ai-service/data/, không commit; Docker: volume ai_data -> /data)
  models/    version model: backbones/<hash>.onnx, v1/ (bản gốc, không xoá được), v2/ ..., current.json, history.jsonl
  samples/   ảnh huấn luyện theo món: <food_id>/<sha1>.jpg (320px), index.jsonl, feats.npz, meta.json
  base/      base_features.npz: đặc trưng 30 món gốc (train + val), tính 1 lần trên Kaggle (../tools/build_base_features.py)
  jobs/      lượt train: <job_id>.json
  Docker: chép base_features.npz vào volume:  docker compose cp base_features.npz ai:/data/base/base_features.npz
  Sao lưu: chép cả thư mục AI_DATA_DIR cùng lúc với dump MySQL / MongoDB ("docker compose down -v" XOÁ volume).

4. Route train thêm món (train_api.py; JSON đúng docs/huong-dan-noi-endpoint-retrain.txt, "name" món do Go điền)
  GET    /models                       version đang chạy + danh sách version
  POST   /models/<v>/activate          đổi version / rollback (nạp nóng, không khởi động lại)
  GET    /samples/<food_id>            số ảnh, số nhóm, danh sách ảnh
  POST   /samples/<food_id>?group=     multipart field "image" 1–20 ảnh (thêm &label=<mã món> lần đầu, &source=kiosk)
  GET    /samples/<food_id>/<sha1>.jpg
  DELETE /samples/<food_id>/<sha1>
  POST   /train                        {"job_id", "foods": [{"food_id", "label"}]}   (1 lượt một lúc, trùng -> 409)
  GET    /train/<job_id>

5. File
  classifier.py     chạy model 2 khúc, nạp nóng version
  model_store.py    kho version (snapshot, rollback)
  model_split.py    tách food30.onnx
  sample_store.py   kho ảnh, chia train / val / test THEO NHÓM (1 video = 1 nhóm)
  nguong.py         bảng ngưỡng mỗi version
  danh_gia.py       cổng kiểm định G1–G4 + câu giải thích cho admin
  train_head.py     cách A: train lại lớp cuối trên CPU
  train_flow.py     1 lượt train: dữ liệu -> train -> cổng -> version mới
  jobs.py           chạy lượt train trong luồng nền
  train_api.py      route HTTP train thêm món
  Công cụ chạy tay: ../tools/ (tach_model.py, build_base_features.py, them_anh.py, kiem_nguong.py)

6. Test (không cần model)
  python test_server.py && python test_reporter.py && python test_decision.py
  python test_model_store.py && python test_sample_store.py && python test_danh_gia.py && python test_jobs.py
