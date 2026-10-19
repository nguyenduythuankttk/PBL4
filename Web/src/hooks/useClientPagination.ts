import { useMemo, useState } from 'react'

/** Phân trang phía trình duyệt cho các API trả về toàn bộ danh sách */
export function useClientPagination<T>(items: T[], pageSize = 10) {
  const [requestedPage, setPage] = useState(1)
  const total = items.length
  const pageCount = Math.max(1, Math.ceil(total / pageSize))
  // lọc làm danh sách ngắn lại thì kéo về trang cuối còn dữ liệu
  const page = Math.min(requestedPage, pageCount)

  const pageItems = useMemo(() => items.slice((page - 1) * pageSize, page * pageSize), [items, page, pageSize])

  return { page, pageCount, pageItems, total, pageSize, setPage }
}
