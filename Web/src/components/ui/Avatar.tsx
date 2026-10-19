import { useState } from 'react'
import { cn } from '../../lib/cn'
import { initials } from '../../lib/format'

export function Avatar({ name, url, className }: { name?: string; url?: string | null; className?: string }) {
  const [brokenUrl, setBrokenUrl] = useState<string | null>(null)
  return (
    <span
      className={cn(
        'grid size-8 shrink-0 place-items-center overflow-hidden rounded-full bg-primary-soft text-xs font-semibold text-primary-soft-fg',
        className,
      )}
      aria-hidden
    >
      {url && brokenUrl !== url ? (
        <img
          src={url}
          alt=""
          className="size-full object-cover"
          referrerPolicy="no-referrer"
          onError={() => setBrokenUrl(url)}
        />
      ) : (
        initials(name)
      )}
    </span>
  )
}
