// Chọn file cho ảnh dạy AI: mô tả lựa chọn, thư mục của ảnh, đọc các mục kéo thả. Không phụ thuộc DOM nên test được: npm test (pick.test.js)

/** Mô tả 1 lựa chọn file: "152 ảnh, 98 thư mục" / "3 ảnh" / "2 video" */
export function describePick(kind, files) {
  if (kind === 'video') return `${files.length} video`
  const images = files.filter((f) => f.type.startsWith('image/'))
  if (kind === 'folder') return `${images.length} ảnh trong ${new Set(images.map(dirOf)).size} thư mục`
  return `${images.length} ảnh`
}

/** Thư mục chứa ảnh: chọn bằng nút "Chọn thư mục" (webkitRelativePath) hoặc kéo thả (_dir, gán lúc đọc) */
export const dirOf = (f) => f._dir ?? f.webkitRelativePath.split('/').slice(0, -1).join('/')

/**
 * Đọc các mục kéo thả (thư mục đọc cả thư mục con) thành các lựa chọn giống bấm nút: ảnh lẻ = 1 lần "Chọn ảnh",
 * ảnh trong thư mục = "Chọn thư mục" (mỗi thư mục 1 nhóm), video = "Chọn video". entries lấy ngay trong sự kiện drop.
 */
export async function droppedPicks(entries) {
  const loose = []
  const inFolders = []
  const videos = []
  const fileOf = (entry) => new Promise((ok, fail) => entry.file(ok, fail))
  const list = (dir) =>
    new Promise((ok, fail) => {
      const reader = dir.createReader()
      const all = []
      const next = () => reader.readEntries((batch) => (batch.length ? (all.push(...batch), next()) : ok(all)), fail) // mỗi lần trả tối đa 100 mục
      next()
    })
  const walk = async (entry, top) => {
    if (entry.isDirectory) {
      for (const e of await list(entry)) await walk(e, false)
      return
    }
    const f = await fileOf(entry)
    if (f.type.startsWith('video/')) videos.push(f)
    else if (!f.type.startsWith('image/')) return
    else if (top) loose.push(f)
    else {
      f._dir = entry.fullPath.split('/').slice(1, -1).join('/')
      inFolders.push(f)
    }
  }
  for (const e of entries) await walk(e, true)
  return [loose.length && { kind: 'images', files: loose }, inFolders.length && { kind: 'folder', files: inFolders }, videos.length && { kind: 'video', files: videos }].filter(Boolean)
}
