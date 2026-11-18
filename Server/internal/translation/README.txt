DỊCH TỰ ĐỘNG CHO APP V2

POST /api/v1/translations (không cần đăng nhập; màn chào/đăng nhập cũng dùng)
Request:  {"source":"vi","target":"en-US","texts":["Đăng nhập","Quán gần đây"]}
Response: {"translations":["Log in","Nearby restaurants"]}

Thứ tự phần tử được giữ nguyên. Lỗi từng câu trả null; app giữ câu nguồn và thử lại
sau. Không đọc TSV. Client gửi mẫu câu trước khi chèn dữ liệu và bảo vệ placeholder.
Không gửi mật khẩu, OTP, token hoặc nội dung người dùng đang nhập đến provider.

CẤU HÌNH
- Thứ tự thử: Google Cloud Translation (có key) → Azure AI Translator (có key) → LibreTranslate (có URL) → MyMemory.
  Nhà cung cấp lỗi / sai key / hết hạn mức thì tự chuyển sang cái sau.
- TRANSLATION_GOOGLE_API_KEY: console.cloud.google.com > APIs & Services > bật "Cloud Translation API" >
  Credentials > Create credentials > API key; sửa key, mục API restrictions chọn chỉ Cloud Translation API.
  Miễn phí 500.000 ký tự/tháng (Basic v2), vượt thì 20 USD / 1 triệu ký tự. Key gửi bằng header X-goog-api-key.
  Mã ngôn ngữ gửi Google: vi, en, ja, zh-CN / zh-TW, pt / pt-PT.
- TRANSLATION_AZURE_KEY: KEY 1 trong portal.azure.com > resource Translator > Keys and Endpoint.
  Gói F0 miễn phí 2 triệu ký tự/tháng.
- TRANSLATION_AZURE_REGION: ô "Location/Region" cùng trang (vd southeastasia). Resource Global để trống.
- TRANSLATION_AZURE_ENDPOINT: để trống (endpoint chung api.cognitive.microsofttranslator.com).
  Mã ngôn ngữ gửi Azure: vi, en, ja, zh-Hans / zh-Hant, pt (Brazil) / pt-pt.
- Không có key Azure / URL Libre: MyMemory public API, không cần API key.
- TRANSLATION_MYMEMORY_EMAIL: email liên hệ tùy chọn theo tài liệu MyMemory.
- TRANSLATION_LIBRE_URL: URL gốc LibreTranslate, không thêm /translate.
  Ví dụ self-host http://localhost:5000; https://libretranslate.com cần API key.
- TRANSLATION_LIBRE_API_KEY: key của instance nếu được yêu cầu.

Khi có LibreTranslate, server ưu tiên provider này và dự phòng bằng MyMemory.
Key chỉ lưu trên server, không đưa vào APK. MyMemory giữ BCP 47 đầy đủ; LibreTranslate
nhận mã ngôn ngữ cơ sở (vi-VN -> vi, en-US -> en, ja-JP -> ja), riêng zh-Hans,
zh-Hant và pt-BR giữ biến thể tương ứng. Provider không hỗ trợ cặp ngôn ngữ thì trả null.
Dịch vụ công cộng có hạn mức; bản dịch mới có thể chưa sẵn sàng khi hết quota/mất mạng.

GIỚI HẠN VÀ CACHE
- 12 chuỗi/batch, tối đa 6000 byte UTF-8/chuỗi, tổng 24000 byte, body 32 KiB.
- MyMemory tự chia đoạn tối đa 500 byte UTF-8 tại ranh giới câu/từ/ký tự hợp lệ.
- 12 yêu cầu provider (cả 1 batch đi trong 1 lượt) và 16 batch đồng thời; timeout cả batch 12 giây.
- Cache tối đa 2048 câu thành công trong bộ nhớ, TTL 24 giờ, khóa nguồn/đích/nội dung.
- Không cache lỗi hoặc kết quả trả lại y nguyên câu nguồn; gộp các request trùng.
- Kiểm tra số lần xuất hiện từng marker ZXQPH<n>QXZ trước khi cache; marker bị mất,
  đổi hoặc nhân đôi khiến câu trả null, nhưng được phép đổi thứ tự theo ngữ pháp.
- IP kết nối: burst 60 request, hồi 1 request/giây. Reverse proxy chia sẻ hạn mức IP.
- HTTP 400: request không hợp lệ; 429: quá tải/hạn mức; 200: danh sách kết quả/null.

KIỂM THỬ (chạy từ Server)
go test ./internal/translation -race
go test ./...
go vet ./internal/translation ./routes

Các test dịch dùng HTTP transport giả lập và httptest recorder, không tốn quota.

TÀI LIỆU PROVIDER
https://mymemory.translated.net/doc/spec.php
https://mymemory.translated.net/doc/usagelimits.php
https://docs.libretranslate.com/guides/api_usage/
https://github.com/LibreTranslate/LibreTranslate/blob/main/libretranslate/language.py
