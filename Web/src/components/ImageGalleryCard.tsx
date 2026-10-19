import { useMutation, useQuery, useQueryClient, type QueryKey } from '@tanstack/react-query'
import { ImagePlus, Star, Trash2 } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { toast } from 'sonner'
import { z } from 'zod'
import { errorMessage } from '../api/errors'
import type { ImageItem } from '../api/types'
import { Button } from './ui/Button'
import { Card, CardBody, CardHeader } from './ui/Card'
import { EmptyState, ErrorState, Skeleton } from './ui/Feedback'
import { Field, Input } from './ui/Field'
import { ImageThumb } from './ui/ImageThumb'
import { ConfirmDialog } from './ui/Modal'

interface ImageGalleryCardProps {
  /** "Món" / "Quán" */
  owner: string
  ownerName: string
  inputId: string
  queryKey: QueryKey
  /** làm mới sau khi thêm / xoá: ảnh bìa còn hiển thị ở trang chi tiết và danh sách */
  refreshKey: QueryKey
  list(signal: AbortSignal): Promise<ImageItem[]>
  add(url: string): Promise<ImageItem[]>
  remove(imageId: number): Promise<void>
}

/** Ảnh của món hoặc quán: thêm từ URL, xoá; ảnh đầu tiên là ảnh bìa */
export function ImageGalleryCard({ owner, ownerName, inputId, queryKey, refreshKey, list, add, remove }: ImageGalleryCardProps) {
  const queryClient = useQueryClient()
  const [url, setUrl] = useState('')
  const [urlError, setUrlError] = useState<string | null>(null)
  const [target, setTarget] = useState<ImageItem | null>(null)

  const images = useQuery({ queryKey, queryFn: ({ signal }) => list(signal) })
  const refresh = () => queryClient.invalidateQueries({ queryKey: refreshKey })

  const adding = useMutation({
    mutationFn: add,
    onSuccess: (created) => {
      queryClient.setQueryData<ImageItem[]>(queryKey, (prev) => [...(prev ?? []), ...created])
      setUrl('')
      toast.success(created[0]?.is_cover ? 'Đã thêm ảnh bìa' : 'Đã thêm ảnh')
      return refresh()
    },
    onError: (err) => setUrlError(errorMessage(err)),
  })

  const removing = useMutation({
    mutationFn: (img: ImageItem) => remove(img.image_id),
    onSuccess: (_, img) => {
      queryClient.setQueryData<ImageItem[]>(queryKey, (prev) => prev?.filter((i) => i.image_id !== img.image_id))
      setTarget(null)
      toast.success('Đã xoá ảnh')
      return refresh()
    },
  })

  const onAdd = (e: FormEvent) => {
    e.preventDefault()
    const value = url.trim()
    if (!z.httpUrl().safeParse(value).success) return setUrlError('URL phải bắt đầu bằng http:// hoặc https://')
    setUrlError(null)
    adding.mutate(value)
  }

  const items = images.data ?? []

  return (
    <Card>
      <CardHeader
        title={`Ảnh của ${owner.toLowerCase()}`}
        description={images.data ? (items.length ? `${items.length} ảnh · ảnh đầu tiên là ảnh bìa` : 'Chưa có ảnh nào') : undefined}
      />
      <CardBody className="space-y-5">
        <form onSubmit={onAdd} noValidate>
          <Field id={inputId} label="Thêm ảnh từ URL" error={urlError ?? undefined}>
            <div className="flex flex-col gap-2 sm:flex-row">
              <Input
                type="url"
                inputMode="url"
                placeholder="https://…/anh.jpg"
                value={url}
                onChange={(e) => {
                  setUrl(e.target.value)
                  setUrlError(null)
                }}
                disabled={adding.isPending}
              />
              <Button type="submit" variant="primary" loading={adding.isPending} disabled={!url.trim()} icon={<ImagePlus />}>
                Thêm ảnh
              </Button>
            </div>
          </Field>
        </form>

        {images.isPending ? (
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-4">
            {[0, 1, 2].map((i) => (
              <Skeleton key={i} className="aspect-[4/3] rounded-tile" />
            ))}
          </div>
        ) : images.error ? (
          <ErrorState message={errorMessage(images.error)} onRetry={() => images.refetch()} retrying={images.isRefetching} />
        ) : items.length === 0 ? (
          <EmptyState
            icon={ImagePlus}
            title={`${owner} chưa có ảnh`}
            description="Ảnh đầu tiên được thêm sẽ tự động trở thành ảnh bìa."
            className="rounded-tile border border-dashed border-line-strong py-10"
          />
        ) : (
          <ul className="stagger grid grid-cols-2 gap-3 sm:grid-cols-3 xl:grid-cols-4">
            {items.map((img, index) => (
              <li key={img.image_id} className="overflow-hidden rounded-tile bg-surface shadow-raised ring-1 ring-edge">
                <div className="relative">
                  <ImageThumb src={img.url} alt={`${ownerName} – ảnh ${index + 1}`} className="aspect-[4/3]" />
                  {img.is_cover && (
                    <span className="absolute top-2 left-2 inline-flex items-center gap-1 rounded-full bg-[rgb(16_24_19/0.62)] px-2 py-0.5 text-[11px] font-medium text-white backdrop-blur-sm">
                      <Star className="size-3" aria-hidden /> Ảnh bìa
                    </span>
                  )}
                </div>
                <div className="flex items-center justify-between gap-2 px-2.5 py-2">
                  <a
                    href={img.url}
                    target="_blank"
                    rel="noreferrer noopener"
                    className="min-w-0 truncate text-xs text-muted hover:text-fg hover:underline"
                    title={img.url}
                  >
                    Ảnh #{img.image_id}
                  </a>
                  <Button
                    variant="danger-ghost"
                    size="icon-sm"
                    onClick={() => setTarget(img)}
                    aria-label={`Xoá ảnh ${index + 1}`}
                    title="Xoá ảnh"
                  >
                    <Trash2 />
                  </Button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </CardBody>

      <ConfirmDialog
        open={!!target}
        title="Xoá ảnh này?"
        confirmLabel="Xoá ảnh"
        loading={removing.isPending}
        error={removing.error ? errorMessage(removing.error) : null}
        onConfirm={() => target && removing.mutate(target)}
        onClose={() => {
          setTarget(null)
          removing.reset()
        }}
      >
        {target && (
          <div className="space-y-3">
            <ImageThumb src={target.url} alt="Ảnh sắp xoá" className="aspect-video rounded-tile" />
            {target.is_cover && (
              <p className="text-muted">Đây là ảnh bìa: ảnh kế tiếp sẽ tự động trở thành ảnh bìa mới.</p>
            )}
          </div>
        )}
      </ConfirmDialog>
    </Card>
  )
}
