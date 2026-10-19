import { Moon, Star } from 'lucide-react'
import type { Store } from '../../api/types'
import { Badge } from '../../components/ui/Feedback'
import { isOvernight } from '../../lib/format'

export function OpenBadge({ store }: { store: Pick<Store, 'is_open'> }) {
  return store.is_open ? <Badge tone="success">Đang mở cửa</Badge> : <Badge>Đã đóng cửa</Badge>
}

export function OpeningHours({ store }: { store: Pick<Store, 'open_time' | 'close_time'> }) {
  return (
    <span className="inline-flex items-center gap-1.5 tabular">
      {store.open_time} – {store.close_time}
      {isOvernight(store.open_time, store.close_time) && (
        <Moon className="size-3.5 text-info" aria-label="mở qua đêm" />
      )}
    </span>
  )
}

export function Rating({ store }: { store: Pick<Store, 'rating' | 'rating_count'> }) {
  if (!store.rating_count) return <span className="text-muted">Chưa có đánh giá</span>
  return (
    <span className="inline-flex items-center gap-1 tabular">
      <Star className="size-3.5 fill-current text-warning" aria-hidden />
      {store.rating.toFixed(1)}
      <span className="text-muted">({store.rating_count})</span>
    </span>
  )
}
