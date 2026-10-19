import { ChevronLeft, ChevronRight } from 'lucide-react'
import { cn } from '../../lib/cn'
import { Button } from './Button'

interface PaginationProps {
  page: number
  pageCount: number
  total: number
  pageSize: number
  onPageChange(page: number): void
  className?: string
}

/** Danh sách số trang rút gọn: 1 … 4 5 6 … 12 */
function pageWindow(page: number, count: number): (number | 'gap')[] {
  if (count <= 7) return Array.from({ length: count }, (_, i) => i + 1)
  const pages = new Set([1, count, page - 1, page, page + 1])
  const sorted = [...pages].filter((p) => p >= 1 && p <= count).sort((a, b) => a - b)
  const out: (number | 'gap')[] = []
  sorted.forEach((p, i) => {
    if (i > 0 && p - sorted[i - 1] > 1) out.push('gap')
    out.push(p)
  })
  return out
}

export function Pagination({ page, pageCount, total, pageSize, onPageChange, className }: PaginationProps) {
  if (total === 0) return null
  const from = (page - 1) * pageSize + 1
  const to = Math.min(page * pageSize, total)

  return (
    <nav
      className={cn('flex flex-col items-center justify-between gap-3 sm:flex-row', className)}
      aria-label="Phân trang"
    >
      <p className="text-sm text-muted tabular">
        Hiển thị <span className="font-medium text-fg">{from}</span>–<span className="font-medium text-fg">{to}</span>{' '}
        trên <span className="font-medium text-fg">{total}</span>
      </p>
      {pageCount > 1 && (
        <div className="flex max-w-full flex-wrap items-center justify-center gap-1">
          <Button
            size="icon-sm"
            variant="ghost"
            onClick={() => onPageChange(page - 1)}
            disabled={page <= 1}
            aria-label="Trang trước"
          >
            <ChevronLeft />
          </Button>
          {pageWindow(page, pageCount).map((p, i) =>
            p === 'gap' ? (
              <span key={`gap-${i}`} className="px-1 text-sm text-muted" aria-hidden>
                …
              </span>
            ) : (
              <Button
                key={p}
                size="icon-sm"
                variant={p === page ? 'primary' : 'ghost'}
                onClick={() => onPageChange(p)}
                aria-label={`Trang ${p}`}
                aria-current={p === page ? 'page' : undefined}
                className="tabular"
              >
                {p}
              </Button>
            ),
          )}
          <Button
            size="icon-sm"
            variant="ghost"
            onClick={() => onPageChange(page + 1)}
            disabled={page >= pageCount}
            aria-label="Trang sau"
          >
            <ChevronRight />
          </Button>
        </div>
      )}
    </nav>
  )
}
