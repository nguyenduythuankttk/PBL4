BẢN DỊCH VI / EN / JA — MỘT NGUỒN CHO APP, WEB, KIOSK
(hợp đồng: Ban-giao/design-bump/HOP-DONG-DA-NGON-NGU.md mục 5)

1. SỬA Ở ĐÂU
   i18n/ui.tsv          chữ cố định: nút, tiêu đề, câu báo của app / web / màn kiosk, tên dị ứng
   i18n/foods.tsv       nội dung 30 món: tên, mô tả, thành phần (mỗi món 3 dòng vi / en / ja)
   i18n/foods_meta.tsv  miền (bac / trung / nam), chay (yes / no / depends), mã dị ứng của từng món

   KHÔNG sửa tay các file sinh ra (dòng đầu có chữ "FILE SINH TỰ ĐỘNG"):
   app   Mobile/app-v2/src/main/res/values*/strings*.xml   (sau khi máy A áp, xem mục 5)
   web   Web/js/shared/i18n/vi.json, en.json, ja.json
   kiosk Firmware/esp32-cam/kiosk_strings.h, Firmware/esp32-cam/fonts/chars.txt
   món   i18n/build/foods_import.json  (gửi POST /admin/foods/import để nạp vào DB)

2. CÁCH MỞ FILE
   Đây là bảng ngăn bằng phím Tab, mã UTF-8. Mở bằng VS Code, hoặc Google Sheets (Tệp > Nhập > Tab).
   Lưu lại đúng dạng "Tab separated values (.tsv)", UTF-8. KHÔNG lưu thành .csv hay .xlsx.
   Excel hay tự xoá dấu cách ở đầu/cuối ô: cẩn thận dòng list_separator (giá trị là dấu phẩy + 1 dấu cách).

3. QUY TẮC KHI SỬA ui.tsv
   - Cột: file | key | vi | en | ja | max_len | platforms | ghi_chu | ja_reviewed | android_attr
   - KHÔNG đổi cột key (app, web, firmware gọi chuỗi bằng key).
   - Giữ nguyên ký hiệu giữ chỗ như trong cột vi: %1$s (chữ), %1$d (số), %d, %s, %%.
     Ví dụ vi "Còn %1$d giây" thì en phải có đúng %1$d: "%1$d seconds left".
   - Chữ để nguyên như khi đọc: gõ ' và " bình thường, script tự thêm ký tự thoát cho Android.
     Muốn xuống dòng thì gõ 2 ký tự \n.
   - max_len: số ký tự tối đa (chữ Nhật / Hán tính 2). Trống = không giới hạn.
   - platforms: app, web, kiosk (ngăn bằng dấu phẩy) = chuỗi dùng ở đâu.
   - Dòng có key "#" là chú thích, key "#!" là chú thích đầu file, key trống là dòng trống:
     chỉ để file strings.xml của app giữ bố cục cũ, không phải chuỗi. Người dịch bỏ qua.
   - android_attr: thuộc tính thêm của app (vd translatable="false" = không dịch, chỉ có tiếng Việt).
   - Thiếu en / ja: app, web, kiosk tự hiện tiếng Việt (không bao giờ hiện ô trống).

4. CHẠY LỆNH (ở thư mục gốc repo, cần Python 3.9 trở lên, không cần cài thêm gì)
   Windows (PowerShell): gõ python thay cho python3. Script tự in UTF-8 nên console cp1252 không làm
   hỏng lệnh; nếu chữ có dấu hiện thành ký tự lạ thì chỉ là hiển thị, mã thoát vẫn đúng.
   python3 scripts/i18n_build.py           sinh lại mọi file
   python3 scripts/i18n_build.py --check   chỉ kiểm, không ghi gì; -v để xem từng cảnh báo
   CI (GitHub Actions, job "Bản dịch i18n") chạy --check ở mỗi PR. CI ĐỎ khi:
     thiếu vi, vượt max_len, ký hiệu giữ chỗ khác nhau giữa các tiếng, quên chạy lệnh sinh lại sau khi sửa TSV.
   Chỉ CẢNH BÁO (không đỏ): thiếu en / ja, JA chưa duyệt.

5. AI LÀM GÌ
   - Claude chat: duyệt cột en, soạn chữ màn kiosk (en, ja), soạn foods.tsv + foods_meta.tsv (30 món).
   - Người dùng: duyệt toàn bộ tiếng Nhật, duyệt xong đặt ja_reviewed = 1 (ui.tsv), reviewed = 1 (foods.tsv).
   - Máy A (Claude Code, app): lần đầu áp bản dịch vào app chạy
       python3 scripts/i18n_build.py --targets app
     values/ sinh ra giống hệt file đang có (chỉ thêm 1 dòng chú thích đầu file); values-en, values-ja được thay
     bằng bản dịch; thêm file strings_allergens.xml. Từ đó thêm / sửa chuỗi app trong ui.tsv, không sửa XML.
     Trước khi áp, --check chỉ cảnh báo nếu values/ lệch ui.tsv (app thêm chuỗi mà chưa đưa vào đây).
   - Máy B: server đa ngôn ngữ, web admin, kiosk dùng các file sinh ra ở trên.
