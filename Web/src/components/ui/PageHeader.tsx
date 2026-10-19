import { ChevronLeft } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { cn } from '../../lib/cn'

interface PageHeaderProps {
  title: ReactNode
  description?: ReactNode
  actions?: ReactNode
  back?: { to: string; label: string }
  meta?: ReactNode
  /** display: tiêu đề cỡ lớn cho trang danh sách */
  size?: 'default' | 'display'
  /** con số đặt cạnh tiêu đề (vd tổng số quán) */
  count?: ReactNode
}

export function BackLink({ to, label }: { to: string; label: string }) {
  return (
    <Link
      to={to}
      viewTransition
      className="-ml-2.5 mb-3 inline-flex min-h-9 items-center gap-1 rounded-full py-1 pr-3.5 pl-2 text-sm font-medium text-muted transition-colors duration-200 hover:bg-fg/[0.05] hover:text-fg"
    >
      <ChevronLeft className="size-4" aria-hidden />
      {label}
    </Link>
  )
}

export function PageHeader({ title, description, actions, back, meta, size = 'default', count }: PageHeaderProps) {
  const display = size === 'display'
  return (
    <header className={display ? 'mb-8 sm:mb-10' : 'mb-7 sm:mb-9'}>
      {back && <BackLink {...back} />}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div className="min-w-0">
          <h1
            className={cn(
              'leading-tight text-balance text-fg',
              display
                ? 'text-[2.25rem] leading-[1.05] font-black tracking-[-0.025em] sm:text-[2.75rem] lg:text-[3.25rem]'
                : 'text-[1.75rem] font-extrabold tracking-[-0.01em] sm:text-[2rem]',
            )}
          >
            {title}
            {/* chỉ để nhìn: số lượng đã được đọc ở thanh công cụ / phân trang */}
            {count != null && (
              <span aria-hidden className="ml-3 inline-block translate-y-[-0.3em] rounded-full bg-primary-soft px-[0.55em] align-middle text-[0.42em] leading-[1.7] font-extrabold tracking-normal text-primary-soft-fg tabular">
                {count}
              </span>
            )}
          </h1>
          {meta && <div className="mt-2.5 flex flex-wrap items-center gap-2">{meta}</div>}
          {description && (
            <p className={cn('max-w-2xl leading-relaxed text-pretty text-muted', display ? 'mt-3 text-base' : 'mt-2 text-[15px]')}>
              {description}
            </p>
          )}
        </div>
        {actions && <div className="flex shrink-0 flex-wrap items-center gap-2">{actions}</div>}
      </div>
    </header>
  )
}
