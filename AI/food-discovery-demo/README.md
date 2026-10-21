# FoodLens

Giao diện tải ảnh hoặc chụp ảnh từ ESP32 để hiển thị một tên món ăn và gợi ý quán theo món đó. Ứng dụng dùng HTML, CSS và JavaScript thuần; máy chủ cục bộ dùng thư viện có sẵn của Python.

## Chạy ứng dụng

Cài Python 3 và bảo đảm lệnh `python` chạy được trên máy. Trong thư mục dự án, nhấp đúp `start-demo.cmd` hoặc chạy:

```powershell
python serve.py --open
```

Trình duyệt mở tại http://127.0.0.1:8767/food-discovery-demo/. Giữ cửa sổ máy chủ đang chạy; nhấn `Ctrl+C` trong cửa sổ đó để dừng.

Nếu cổng mặc định đang được sử dụng, chọn cổng khác:

```powershell
python serve.py --port 8768 --open
```

## Cách sử dụng

1. **Tải ảnh từ thiết bị:** chọn hoặc kéo thả ảnh JPG, PNG, GIF hoặc WebP, tối đa 8 MB. Có thể bấm **Dùng ảnh mẫu** để thử nhanh.
2. **Nhận diện thử:** mỗi lượt trả về một tên món và độ tin cậy mẫu. Quán gợi ý được tạo theo tên món đó.
3. **Camera ESP32:** bấm **Kết nối ESP32**, sau đó **Chụp & nhận diện thử** hoặc **Chụp tự động**. **Tạm dừng** giữ khung hình cuối và dừng stream; **Tiếp tục** mở lại stream. Ngắt kết nối hoặc chuyển sang tab tải ảnh sẽ dừng stream và chụp tự động.
4. **Quán gợi ý:** lọc theo bán kính, điểm sao và cách sắp xếp. **Tìm trên bản đồ** mở Google Maps để tìm món ăn quanh tọa độ đã cấu hình.
5. **Lịch sử:** nhập tên hiển thị để dùng tài khoản demo, rồi chọn **Lưu vào lịch sử**. Có thể mở lại hoặc xóa từng kết quả đã lưu.

## Phạm vi hiện tại

Camera sử dụng stream và ảnh chụp thật từ ESP32. Phần AI hiện chạy mô phỏng: chưa phân tích ảnh tải lên hoặc ảnh chụp, chưa gửi ảnh tới mô hình nhận diện. Tên món và độ tin cậy lấy từ cấu hình mẫu.

Tên quán, điểm sao, lượt đánh giá và khoảng cách là dữ liệu minh họa, chưa kết nối dịch vụ tìm quán. Liên kết Google Maps thực hiện tìm kiếm riêng; không xác nhận các quán minh họa tồn tại. Vị trí ở `FOOD_DEMO_CONFIG.location` trong `index.html` là tọa độ ví dụ, chưa lấy vị trí thực của người dùng.

Tài khoản demo chỉ dùng tên hiển thị, không có mật khẩu hay máy chủ xác thực. Lịch sử lưu trong trình duyệt theo tên tài khoản, không đồng bộ sang máy khác và không có cơ chế bảo vệ như tài khoản thật. Ảnh được giữ lâu dài khi người dùng chọn lưu kết quả; xóa dữ liệu trang trong trình duyệt cũng xóa lịch sử.

Lịch sử dùng đường dẫn ảnh mẫu cũ được tự động chuyển sang ảnh mẫu hiện tại để tiếp tục mở được. Ảnh cá nhân đã tải lên và ảnh đã chụp được giữ nguyên.

## Cấu hình ESP32

Sửa `FOOD_DEMO_CONFIG.camera` ở đầu `index.html` khi địa chỉ camera thay đổi:

```js
camera: {
  baseUrl: 'http://192.168.1.14',
  streamUrl: 'http://192.168.1.14:81/stream'
}
```

- `baseUrl`: trang điều khiển ESP32, được mở bằng liên kết **Mở trang ESP32**.
- `streamUrl`: đường dẫn trả về hình MJPEG. Nếu firmware dùng cổng hoặc đường dẫn khác, cập nhật giá trị này tương ứng.

Máy chạy giao diện cần truy cập được ESP32 trong mạng nội bộ. Nếu chưa có hình sau khoảng 12 giây, giao diện báo lỗi để kết nối lại. Kiểm tra nguồn điện, địa chỉ IP và đóng stream ở tab khác nếu thiết bị giới hạn số kết nối.

Ứng dụng chụp khung hình bằng canvas. ESP32 cần cho phép truy cập ảnh từ trang này qua CORS, chẳng hạn trả header `Access-Control-Allow-Origin: *`. Bản máy chủ cục bộ dùng HTTP; khi chuyển sang HTTPS, cần xử lý việc trình duyệt có thể chặn stream HTTP.

## Các tệp trong dự án

| Tệp | Vai trò |
| --- | --- |
| `index.html` | Cấu trúc giao diện, cấu hình ảnh mẫu, vị trí và ESP32. |
| `styles.css` | Màu sắc, bố cục và hiển thị trên màn hình nhỏ. |
| `app.js` | Tải ảnh, camera, mô phỏng nhận diện, gợi ý quán và lịch sử. |
| `serve.py` | Máy chủ HTTP cục bộ và tùy chọn mở trình duyệt. |
| `start-demo.cmd` | Lệnh khởi động nhanh trên Windows. |
| `assets/favicon.svg` | Biểu tượng trang. |
| `assets/foodlens-sample.png` | Ảnh minh họa tạo mới bằng công cụ tạo ảnh, dùng cho ảnh mẫu, kết quả mẫu và nền thẻ quán. |
| `assets/foodlens-sample.prompt.txt` | Mô tả dùng để tạo ảnh minh họa. |

## Khi kết nối dịch vụ thật

Thay luồng mô phỏng trong `app.js` bằng API nhận ảnh và trả về một tên món cùng độ tin cậy cho mỗi ảnh. Dùng tên món và tọa độ để tìm quán qua máy chủ. Nếu cần đồng bộ lịch sử, bổ sung xác thực và lưu trữ riêng theo người dùng; luồng xem kết quả và quán gợi ý hiện không yêu cầu đăng nhập.
