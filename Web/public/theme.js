// Áp dụng giao diện sáng/tối trước khi vẽ trang để không bị nháy màu (nạp đồng bộ trong <head>).
// js/shared/layout.js lưu giá trị dạng JSON ("dark" có dấu nháy) nên phải JSON.parse
try {
  var t = JSON.parse(localStorage.getItem('pbl4.admin.theme'))
  if (t === 'dark' || (t !== 'light' && matchMedia('(prefers-color-scheme: dark)').matches))
    document.documentElement.classList.add('dark')
} catch {}
