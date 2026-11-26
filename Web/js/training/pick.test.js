// node --test: đọc mục kéo thả (thư mục lồng nhau, thư mục > 100 mục), mô tả lựa chọn, thư mục của ảnh
import assert from 'node:assert/strict'
import test from 'node:test'
import { describePick, dirOf, droppedPicks } from './pick.js'

// Giả FileSystemEntry của Chrome: file(ok), createReader().readEntries(ok) trả từng lô tối đa 100 mục rồi lô rỗng
const file = (fullPath, type) => {
  const f = { name: fullPath.split('/').pop(), type, webkitRelativePath: '' }
  return { isDirectory: false, fullPath, file: (ok) => ok(f) }
}
const dir = (fullPath, children) => ({
  isDirectory: true,
  fullPath,
  createReader() {
    let i = 0
    return {
      readEntries(ok) {
        const batch = children.slice(i, i + 100)
        i += batch.length
        setTimeout(() => ok(batch))
      },
    }
  },
})

test('kéo thả nhiều thư mục + ảnh lẻ + video: tách đúng 3 kiểu, giữ thư mục của từng ảnh', async () => {
  const many = Array.from({ length: 130 }, (_, i) => file(`/goc/nhieu/${i}.jpg`, 'image/jpeg'))
  const picks = await droppedPicks([
    dir('/goc', [
      dir('/goc/trang001', [file('/goc/trang001/a.jpg', 'image/jpeg'), file('/goc/trang001/b.jpg', 'image/jpeg')]),
      dir('/goc/trang002', [file('/goc/trang002/c.png', 'image/png'), file('/goc/trang002/quay.mp4', 'video/mp4')]),
      dir('/goc/nhieu', many),
      file('/goc/nguon.csv', 'text/csv'),
    ]),
    dir('/rieng', [file('/rieng/d.webp', 'image/webp')]),
    file('/le.jpg', 'image/jpeg'),
    file('/clip.mov', 'video/quicktime'),
  ])
  assert.deepEqual(
    picks.map((p) => [p.kind, p.files.length]),
    [
      ['images', 1],
      ['folder', 134],
      ['video', 2],
    ],
  )
  const folder = picks.find((p) => p.kind === 'folder').files
  assert.deepEqual([...new Set(folder.map(dirOf))], ['goc/trang001', 'goc/trang002', 'goc/nhieu', 'rieng'])
  assert.equal(describePick('folder', folder), '134 ảnh trong 4 thư mục')
  assert.equal(describePick('images', picks[0].files), '1 ảnh')
  assert.equal(describePick('video', picks[2].files), '2 video')
})

test('ảnh chọn bằng nút "Chọn thư mục" lấy thư mục từ webkitRelativePath', () => {
  const files = [
    { type: 'image/jpeg', webkitRelativePath: 'web-theo-nhom/trang001/a.jpg' },
    { type: 'image/jpeg', webkitRelativePath: 'web-theo-nhom/trang002/b.jpg' },
    { type: 'text/csv', webkitRelativePath: 'web-theo-nhom/nguon.csv' },
  ]
  assert.equal(dirOf(files[0]), 'web-theo-nhom/trang001')
  assert.equal(describePick('folder', files), '2 ảnh trong 2 thư mục')
})

test('thả mục không có ảnh / video: không ra lựa chọn nào', async () => {
  assert.deepEqual(await droppedPicks([file('/ghi-chu.txt', 'text/plain'), dir('/rong', [])]), [])
})
