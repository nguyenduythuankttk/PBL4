BẢN DỊCH VI / EN / JA — MỘT NGUỒN CHO APP, WEB, KIOSK
(hợp đồng: Ban-giao/design-bump/HOP-DONG-DA-NGON-NGU.md mục 5)

1. SỬA Ở ĐÂU
   i18n/ui.tsv          chữ cố định: nút, tiêu đề, câu báo của app / web / màn kiosk, tên dị ứng
   i18n/foods.tsv       nội dung 30 món: tên, mô tả, thành phần (mỗi món 3 dòng vi / en / ja)
   i18n/foods_meta.tsv  miền (bac / trung / nam), chay (yes / no / depends), mã dị ứng của từng món

   KHÔNG sửa tay các file sinh ra (dòng đầu có chữ "FILE SINH TỰ ĐỘNG"):
   app   Mobile/app-v2/src/main/res/values*/strings*.xml   (sau khi máy A áp, xem mục 5)
   web   Web/js/shared/i18n/vi.json, en.json, ja.json
   kiosk Firmware/kiosk/kiosk_fw/chuoi.h (chữ màn, tên chuỗi firmware ở KIOSK_IDS trong script), mon.h (tên 30 món)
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
   - SỐ NHIỀU (chuỗi "số + danh từ", vd "1 day" / "5 days"): 2 dòng liền nhau, key thêm "#one" và "#other".
       ten#one     vi trống | en "%1$d day"  | ja trống       (chỉ tiếng Anh có dạng số ít)
       ten#other   vi "%1$d ngày" | en "%1$d days" | ja "%1$d日"
     Tiếng Việt, tiếng Nhật chỉ điền dòng #other. Có tiếng Anh thì phải đủ cả 2 dòng.
     Cả 2 dạng giữ đúng ký hiệu giữ chỗ của dòng #other tiếng Việt. Cột file, platforms, android_attr giống nhau.
     App sinh <plurals> (gọi bằng pluralStringResource(R.plurals.ten, so, ...)); web sinh {"one": …, "other": …}.
     Chuỗi có 2 số (vd "Đã thử %1$d trên %2$d món"): app chọn dạng theo số nào thì ghi ở ghi_chu.
     Kiosk KHÔNG dùng số nhiều: viết câu tránh số ít / nhiều (vd "5 s").
   - Chữ kiosk dùng ký hiệu kiểu printf: %s, %d, %% (firmware không hiểu %1$s; --check báo lỗi nếu có).

4. CHẠY LỆNH (ở thư mục gốc repo, cần Python 3.9 trở lên, không cần cài thêm gì)
   Windows (PowerShell): gõ python thay cho python3. Script tự in UTF-8 nên console cp1252 không làm
   hỏng lệnh; nếu chữ có dấu hiện thành ký tự lạ thì chỉ là hiển thị, mã thoát vẫn đúng.
   python3 scripts/i18n_build.py           sinh lại mọi file
   python3 scripts/i18n_build.py --check   chỉ kiểm, không ghi gì; -v để xem từng cảnh báo
   python3 scripts/test_i18n_build.py      tự kiểm các luật của --check (khi sửa script)
   CI (GitHub Actions, job "Bản dịch i18n") chạy --check ở mỗi PR. CI ĐỎ khi:
     thiếu vi, vượt max_len, ký hiệu giữ chỗ khác nhau giữa các tiếng, quên chạy lệnh sinh lại sau khi sửa TSV,
     số nhiều sai dạng (vi/ja có #one, en thiếu 1 trong 2 dạng, kiosk dùng số nhiều), chuỗi kiosk có %1$s.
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

6. BẢN NHÁP DỊCH MÁY (chỉ để duyệt, không bao giờ vào app / web / kiosk trực tiếp)
   export TRANSLATION_GOOGLE_API_KEY=...       khoá Google Cloud Translation (giữ bí mật, không dán vào chat)
   python3 scripts/i18n_draft.py               dịch ô en / ja đang trống từ vi, mặc định tối đa 20000 ký tự / lần
   Kết quả: i18n/_nhap/may-dich-<ngày>-ui.tsv và -foods.tsv (cùng cột file gốc + cột nguon). Thư mục _nhap/ không
   commit. Claude chat dùng file nháp khi duyệt en, người dùng khi duyệt ja; ô đã duyệt mới chép sang ui.tsv / foods.tsv.
   - Không đụng ô đã có chữ, không ghi vào ui.tsv / foods.tsv.
   - KHÔNG dịch máy foods_meta.tsv: miền, chay, MÃ DỊ ỨNG (dịch sai thì du khách dị ứng ăn nhầm).
   - Ký hiệu giữ chỗ (%1$s, %d…) bị mất / thừa sau khi dịch thì ô đó bị bỏ, script in lý do.
   - Chưa có khoá: script chỉ in số ký tự sẽ gửi rồi dừng. Thêm --mymemory để dùng MyMemory miễn phí (kém hơn).
   - python3 scripts/test_i18n_draft.py: tự kiểm với server giả (CI chạy), không gọi mạng thật.
