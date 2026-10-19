import { ImageOff } from 'lucide-react'
import { useState, type CSSProperties } from 'react'
import { useViewTransitionState } from 'react-router'
import { cn } from '../../lib/cn'

interface ImageThumbProps {
  src: string | null | undefined
  alt: string
  className?: string
  style?: CSSProperties
  /** ảnh ở đầu trang: tải và giải mã ngay để View Transition chụp được ảnh thật */
  eager?: boolean
}

/** Ảnh từ URL ngoài (người dùng nhập), có ô thay thế khi URL hỏng */
export function ImageThumb({ src, alt, className, style, eager }: ImageThumbProps) {
  const [failedSrc, setFailedSrc] = useState<string | null>(null)
  const broken = !src || failedSrc === src

  return (
    <div className={cn('relative overflow-hidden bg-subtle', className)} style={style}>
      {broken ? (
        <div className="grid size-full place-items-center text-muted" title={src ? 'Không tải được ảnh' : 'Chưa có ảnh'}>
          <ImageOff className="size-1/3 max-h-6 max-w-6" aria-hidden />
          <span className="sr-only">{src ? 'Không tải được ảnh' : 'Chưa có ảnh'}</span>
        </div>
      ) : (
        <img
          src={src}
          alt={alt}
          loading={eager ? 'eager' : 'lazy'}
          decoding={eager ? 'sync' : 'async'}
          referrerPolicy="no-referrer"
          onError={() => setFailedSrc(src)}
          className="size-full object-cover"
        />
      )}
    </div>
  )
}

/** Ảnh nhỏ trong danh sách: khi chuyển sang trang chi tiết `to`, ảnh nở thành ảnh bìa (cùng tên "cover" với DetailHero) */
export function CoverThumb({ to, ...props }: ImageThumbProps & { to: string }) {
  const morphing = useViewTransitionState(to)
  return <ImageThumb {...props} style={morphing ? { viewTransitionName: 'cover' } : undefined} />
}
