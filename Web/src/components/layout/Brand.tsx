import { cn } from '../../lib/cn'

/** inverse: dùng trên nền màu nhấn (khay xanh lá dứa đậm) */
export function BrandMark({ className, inverse }: { className?: string; inverse?: boolean }) {
  // viết đủ tên class để Tailwind quét được
  const disc = inverse ? 'fill-primary-fg' : 'fill-primary'
  const fill = inverse ? 'fill-primary' : 'fill-primary-fg'
  const stroke = inverse ? 'stroke-primary' : 'stroke-primary-fg'
  return (
    <svg viewBox="0 0 32 32" className={cn('size-8', className)} aria-hidden>
      <circle cx="16" cy="16" r="16" className={disc} />
      <path d="M8.5 16.5h15a7.5 7.5 0 0 1-15 0Z" className={fill} />
      <path
        d="M12.5 13c0-1.8 1.3-2.3 1.3-4M16.5 13c0-1.8 1.3-2.3 1.3-4"
        className={stroke}
        strokeWidth="1.7"
        strokeLinecap="round"
        fill="none"
      />
    </svg>
  )
}

export function Brand({ inverse, tagline = true }: { inverse?: boolean; tagline?: boolean }) {
  return (
    <div className="flex items-center gap-2.5">
      <BrandMark inverse={inverse} />
      <div className="leading-tight">
        <p className={cn('font-display text-base font-extrabold tracking-[-0.01em]', inverse ? 'text-primary-fg' : 'text-fg')}>
          PBL4
        </p>
        {tagline && <p className={cn('text-xs', inverse ? 'text-primary-fg/75' : 'text-muted')}>Quản trị món ăn & quán</p>}
      </div>
    </div>
  )
}
