import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Check, ExternalLink, MapPin, Phone, X } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { toast } from 'sonner'
import { errorMessage } from '../../api/errors'
import { queryKeys } from '../../api/queryKeys'
import { approveStoreSuggestion, listStoreSuggestions, rejectStoreSuggestion } from '../../api/stores'
import type { StoreSuggestion } from '../../api/types'
import { ReviewAuthor } from '../../components/ReviewsCard'
import { Button } from '../../components/ui/Button'
import { Card, CardBody, CardHeader } from '../../components/ui/Card'
import { ErrorState, LoadingBlock } from '../../components/ui/Feedback'
import { ImageThumb } from '../../components/ui/ImageThumb'
import { ConfirmDialog } from '../../components/ui/Modal'
import { formatDateTime, mapsUrl } from '../../lib/format'
import { OpeningHours } from './storeStatus'

/** Đề nghị quán từ người dùng (app Mobile): duyệt thì thành quán thật, từ chối thì xoá. */
export function StoreSuggestions() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [rejecting, setRejecting] = useState<StoreSuggestion | null>(null)
  const suggestions = useQuery({ queryKey: queryKeys.storeSuggestions, queryFn: ({ signal }) => listStoreSuggestions(signal) })

  const approve = useMutation({
    mutationFn: (s: StoreSuggestion) => approveStoreSuggestion(s.suggestion_id),
    onSuccess: (store) => {
      // Toaster nằm ngoài Router nên không dùng <Link> trong toast
      toast.success(`Đã thêm quán “${store.name}”`, { action: { label: 'Xem quán', onClick: () => navigate(`/stores/${store.store_id}`) } })
      return queryClient.invalidateQueries({ queryKey: queryKeys.allStores })
    },
    onError: (err) => toast.error(errorMessage(err)),
  })
  const reject = useMutation({
    mutationFn: (s: StoreSuggestion) => rejectStoreSuggestion(s.suggestion_id),
    onSuccess: () => {
      setRejecting(null)
      toast.success('Đã từ chối đề nghị')
      return queryClient.invalidateQueries({ queryKey: queryKeys.storeSuggestions })
    },
  })

  if (suggestions.error) {
    return (
      <Card className="mb-6">
        <ErrorState message={errorMessage(suggestions.error)} onRetry={() => suggestions.refetch()} retrying={suggestions.isRefetching} />
      </Card>
    )
  }
  const items = suggestions.data ?? []

  return (
    <Card className="mb-6">
      <CardHeader title={`Quán đề xuất chờ duyệt${suggestions.isPending ? '' : ` (${items.length})`}`} description="Quán chỉ hiện trong ứng dụng sau khi được duyệt. Duyệt xong có thể sửa thông tin và thêm menu như quán bình thường." />
      <CardBody>
        {suggestions.isPending ? <LoadingBlock className="py-6" label="Đang tải quán đề xuất…" /> : !items.length ? (
          <p className="py-3 text-sm text-muted" role="status">Không có quán đề xuất đang chờ duyệt.</p>
        ) : (
        <ul className="divide-y divide-line">
          {items.map((s) => {
            const busy = approve.isPending || reject.isPending
            return (
              <li key={s.suggestion_id} className="flex flex-col gap-4 py-4 first:pt-0 last:pb-0 lg:flex-row lg:items-start lg:justify-between">
                <div className="min-w-0 space-y-2">
                  <p className="font-display text-base font-bold text-fg">{s.name}</p>
                  <p className="flex items-start gap-1.5 text-sm text-muted">
                    <MapPin className="mt-0.5 size-4 shrink-0" aria-hidden />
                    <span>
                      {s.address} ·{' '}
                      <a href={mapsUrl(s.latitude, s.longitude)} target="_blank" rel="noreferrer noopener" className="inline-flex items-center gap-1 text-primary hover:underline">
                        Xem bản đồ <ExternalLink className="size-3.5" aria-hidden />
                      </a>
                    </span>
                  </p>
                  <p className="flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-muted">
                    <OpeningHours store={s} />
                    {s.phone && <span className="inline-flex items-center gap-1.5"><Phone className="size-4" aria-hidden />{s.phone}</span>}
                  </p>
                  {s.images.length > 0 && (
                    <ul className="flex flex-wrap gap-2">
                      {s.images.map((url, i) => (
                        <li key={url}>
                          <a href={url} target="_blank" rel="noreferrer noopener" className="block rounded-tile">
                            <ImageThumb src={url} alt={`${s.name} – ảnh ${i + 1}`} className="size-20 rounded-tile ring-1 ring-edge" />
                          </a>
                        </li>
                      ))}
                    </ul>
                  )}
                  <div className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted">
                    <ReviewAuthor id={s.user_id} />
                    <time dateTime={s.created_at}>{formatDateTime(s.created_at)}</time>
                  </div>
                </div>
                <div className="flex shrink-0 gap-2">
                  <Button variant="danger-ghost" icon={<X />} disabled={busy} onClick={() => setRejecting(s)}>
                    Từ chối
                  </Button>
                  <Button variant="primary" icon={<Check />} disabled={busy} loading={approve.isPending && approve.variables?.suggestion_id === s.suggestion_id} onClick={() => approve.mutate(s)}>
                    Duyệt
                  </Button>
                </div>
              </li>
            )
          })}
        </ul>
        )}
      </CardBody>

      <ConfirmDialog
        open={!!rejecting}
        title="Từ chối đề nghị này?"
        confirmLabel="Từ chối"
        loading={reject.isPending}
        error={reject.error ? errorMessage(reject.error) : null}
        onConfirm={() => rejecting && reject.mutate(rejecting)}
        onClose={() => {
          setRejecting(null)
          reject.reset()
        }}
      >
        Đề nghị “{rejecting?.name}” sẽ bị xoá và không thành quán.
      </ConfirmDialog>
    </Card>
  )
}
