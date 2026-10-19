import type { ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { ImageThumb } from './ImageThumb'
import { BackLink } from './PageHeader'
import { Skeleton } from './Feedback'

export interface HeroFact {
  label: string
  value: ReactNode
  sub?: ReactNode
}

interface DetailHeroProps {
  back: { to: string; label: string }
  title: ReactNode
  meta?: ReactNode
  /** một câu mô tả ngắn ngay dưới tên */
  lede?: ReactNode
  facts?: HeroFact[]
  actions?: ReactNode
  image?: { src: string | null | undefined; alt: string }
}

/**
 * Đầu trang chi tiết: cùng "khay" xanh nhạt với trang đăng nhập, tên cỡ lớn,
 * vài con số chính và ảnh bìa (nếu có) đặt trong khay.
 */
export function DetailHero({ back, title, meta, lede, facts, actions, image }: DetailHeroProps) {
  const hasImage = !!image?.src
  return (
    <header className="mb-6 sm:mb-8">
      <BackLink {...back} />
      <div
        className={cn(
          'grid gap-3 rounded-panel bg-primary-soft p-2.5 sm:p-3',
          hasImage && 'lg:grid-cols-[minmax(0,1fr)_minmax(0,20rem)] xl:grid-cols-[minmax(0,1fr)_minmax(0,24rem)]',
        )}
      >
        <div className="flex min-w-0 flex-col px-3.5 pt-4 pb-3.5 sm:px-6 sm:pt-7 sm:pb-6">
          {meta && <div className="mb-4 flex flex-wrap items-center gap-2">{meta}</div>}
          <h1 className="text-[2.25rem] leading-[1.04] font-black tracking-[-0.025em] text-balance text-primary-soft-fg sm:text-[2.75rem] lg:text-[3.25rem]">
            {title}
          </h1>
          {lede && <div className="mt-3 max-w-2xl text-[15px] leading-relaxed text-pretty text-fg/75 sm:text-base">{lede}</div>}

          {facts && facts.length > 0 && (
            <dl className="mt-7 flex flex-wrap gap-x-10 gap-y-5">
              {facts.map((f) => (
                <div key={f.label} className="min-w-0">
                  <dt className="text-[13px] font-medium text-primary-soft-fg/80">{f.label}</dt>
                  <dd className="mt-1.5 font-display text-[1.65rem] leading-none font-extrabold tracking-[-0.01em] text-primary-soft-fg tabular sm:text-[1.9rem]">
                    {f.value}
                  </dd>
                  {f.sub && <dd className="mt-1.5 text-xs text-primary-soft-fg/80">{f.sub}</dd>}
                </div>
              ))}
            </dl>
          )}

          {actions && <div className="mt-auto flex flex-wrap items-center gap-2 pt-7">{actions}</div>}
        </div>

        {hasImage && (
          <ImageThumb
            src={image.src}
            alt={image.alt}
            eager
            style={{ viewTransitionName: 'cover' }}
            className="aspect-[16/10] rounded-tile ring-1 ring-edge lg:aspect-auto lg:min-h-72"
          />
        )}
      </div>
    </header>
  )
}

export function DetailHeroSkeleton({ label }: { label: string }) {
  return (
    <div aria-busy="true" aria-label={label}>
      <Skeleton className="mb-4 h-4 w-20" />
      <div className="mb-8 rounded-panel bg-primary-soft/70 px-6 pt-8 pb-7 sm:px-9">
        <Skeleton className="mb-5 h-5 w-32 bg-surface/70" />
        <Skeleton className="h-11 w-2/3 max-w-md bg-surface/70" />
        <Skeleton className="mt-8 h-8 w-56 bg-surface/70" />
      </div>
      <Skeleton className="h-56 w-full rounded-card" />
    </div>
  )
}
