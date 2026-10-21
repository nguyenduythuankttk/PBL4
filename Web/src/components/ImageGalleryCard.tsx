import { useMutation, useQuery, useQueryClient, type QueryKey } from '@tanstack/react-query'
import { ImagePlus, Star, Trash2, Upload } from 'lucide-react'
import { useRef, useState } from 'react'
import { toast } from 'sonner'
import { IMAGE_TYPES, imageFilesError } from '../api/client'
import { errorMessage } from '../api/errors'
import type { ImageItem } from '../api/types'
import { Button } from './ui/Button'
import { Card, CardBody, CardHeader } from './ui/Card'
import { EmptyState, ErrorState, Skeleton } from './ui/Feedback'
import { Field } from './ui/Field'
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
  extraRefreshKeys?: QueryKey[]
  minimumImages?: number
  list(signal: AbortSignal): Promise<ImageItem[]>
  /** Gửi file lên server, server tải lên R2 rồi lưu link */
  upload(files: File[]): Promise<ImageItem[]>
  /** số file tối đa mỗi lần tải */
  maxFiles?: number
  remove(imageId: number): Promise<void>
}

/** Ảnh của món hoặc quán: tải từ máy lên, xoá; ảnh đầu tiên là ảnh bìa */
export function ImageGalleryCard({ owner, ownerName, inputId, queryKey, refreshKey, extraRefreshKeys = [], minimumImages = 0, list, upload, maxFiles = 1, remove }: ImageGalleryCardProps) {
  const queryClient = useQueryClient()
  const [uploadError, setUploadError] = useState<string | null>(null)
  const [target, setTarget] = useState<ImageItem | null>(null)
  const fileInput = useRef<HTMLInputElement>(null)

  const images = useQuery({ queryKey, queryFn: ({ signal }) => list(signal) })
  const refresh = () => Promise.all([queryClient.invalidateQueries({ queryKey }), ...[refreshKey, ...extraRefreshKeys].map((key) => queryClient.invalidateQueries({ queryKey: key }))])

  const uploading = useMutation({
    mutationFn: upload,
    onSuccess: (created) => {
      queryClient.setQueryData<ImageItem[]>(queryKey, (prev) => [...(prev ?? []), ...created])
      toast.success(created.length > 1 ? `Đã thêm ${created.length} ảnh` : created[0]?.is_cover ? 'Đã thêm ảnh bìa' : 'Đã thêm ảnh')
      return refresh()
    },
    onError: (err) => setUploadError(errorMessage(err)),
  })

  const onFiles = (list: FileList | null) => {
    const files = Array.from(list ?? [])
    if (fileInput.current) fileInput.current.value = '' // chọn lại cùng file vẫn kích hoạt onChange
    if (!files.length) return
    const error = imageFilesError(files, maxFiles)
    setUploadError(error)
    if (!error) uploading.mutate(files)
  }

  const removing = useMutation({
    mutationFn: (img: ImageItem) => remove(img.image_id),
    onSuccess: (_, img) => {
      queryClient.setQueryData<ImageItem[]>(queryKey, (prev) => prev?.filter((i) => i.image_id !== img.image_id))
      setTarget(null)
      toast.success('Đã xoá ảnh')
      return refresh()
    },
  })

  const items = images.data ?? []

  return (
    <Card>
      <CardHeader
        title={`Ảnh của ${owner.toLowerCase()}`}
        description={images.data ? (items.length ? `${items.length} ảnh · ảnh đầu tiên là ảnh bìa` : 'Chưa có ảnh nào') : undefined}
      />
      <CardBody className="space-y-5">
        <Field id={inputId} label="Thêm ảnh" hint="JPEG, PNG hoặc WebP, tối đa 5MB mỗi ảnh." error={uploadError ?? undefined}>
          <div>
            <input
              ref={fileInput}
              id={inputId}
              type="file"
              accept={IMAGE_TYPES.join(',')}
              multiple={maxFiles > 1}
              hidden
              onChange={(e) => onFiles(e.target.files)}
            />
            <Button variant="primary" loading={uploading.isPending} icon={<Upload />} onClick={() => fileInput.current?.click()}>
              Tải ảnh lên
            </Button>
          </div>
        </Field>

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
                    disabled={items.length <= minimumImages}
                    title={items.length <= minimumImages ? 'Món phải có ít nhất một ảnh' : 'Xoá ảnh'}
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
