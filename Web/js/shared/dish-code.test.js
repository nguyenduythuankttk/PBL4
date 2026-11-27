// Chạy: cd Web && npm test. Kết quả mong đợi lấy từ AI/ai-service/labels_map.py to_dish_code: sửa 1 bên thì sửa cả 2.
import assert from 'node:assert/strict'
import test from 'node:test'
import { dishCode, labelField } from './dish-code.js'

test('dishCode khớp to_dish_code của AI', () => {
  const cases = [
    ['Bún chả', 'bun_cha'],
    ['Đậu hũ', 'dau_hu'],
    ['BÚN BÒ Huế', 'bun_bo_hue'],
    ['  pho_bo  ', 'pho_bo'],
    ['Phở--Bò!!', 'pho_bo'],
    ['Bánh căn mới', 'banh_can_moi'],
    ['Cơm tấm 2', 'com_tam_2'],
    ['bun-cha.hn', 'bun_cha_hn'],
    ['__a__b__', 'a_b'],
    ['a\tb', 'a_b'],
    ['ｐｈｏ', 'pho'], // chữ full-width (bộ gõ tiếng Nhật)
    ['ﬁsh', 'fish'],
    ['x²', 'x2'],
    ['søup', 'sup'], // ngoài ASCII mà không tách dấu được thì bỏ hẳn, không thành "_"
    ['a日b', 'ab'],
    ['Ðặc biệt', 'ac_biet'], // Ð (U+00D0) không phải Đ (U+0110)
    ['Gỏi cuốn 🍤', 'goi_cuon'],
    ['日本', ''],
    ['!!!', ''],
    ['', ''],
    [null, ''],
  ]
  for (const [input, want] of cases) {
    assert.equal(dishCode(input), want, `dishCode(${JSON.stringify(input)})`)
    assert.equal(dishCode(want), want, `dishCode không đổi mã đã chuẩn: ${want}`)
  }
})

test('labelField: label đang lưu không sửa thì giữ nguyên, còn lại đổi sang mã chuẩn', () => {
  assert.equal(labelField('Tau-Hu', 'Tau-Hu'), 'Tau-Hu') // dòng cũ: sửa mô tả không kéo theo PATCH label
  assert.equal(labelField('Tau Hu', 'Tau-Hu'), 'tau_hu') // admin sửa label thì lưu mã chuẩn
  assert.equal(labelField('Bún chả', undefined), 'bun_cha') // tạo mới
  assert.equal(labelField('日本', undefined), '日本') // không còn chữ / số: giữ nguyên để form báo lỗi
})
