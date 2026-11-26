// Mã món chuẩn, giống hệt AI labels_map.to_dish_code (server lưu label món ở dạng này):
// đ/Đ -> d, bỏ dấu (NFKD), bỏ ký tự ngoài ASCII, chữ thường, mỗi cụm ký tự khác [a-z0-9] -> "_", bỏ "_" hai đầu.
// "Bún chả" -> "bun_cha". Kiểm tra: npm test (dish-code.test.js)
export const dishCode = (s) =>
  String(s ?? '')
    .replace(/[đĐ]/g, 'd')
    .normalize('NFKD')
    .replace(/[\u0080-\uffff]/g, '') // mọi đơn vị UTF-16 ngoài ASCII, kể cả nửa cặp surrogate của emoji
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '_')
    .replace(/^_|_$/g, '')

// Ô label của form món: label đang lưu (saved, có thể là dòng cũ chưa chuẩn như "Tau-Hu") mà admin không sửa thì giữ nguyên
// để PATCH không gửi label; còn lại đổi sang mã chuẩn, không còn chữ / số nào thì giữ nguyên để form báo lỗi.
export const labelField = (value, saved) => (value === saved ? value : dishCode(value) || value)
