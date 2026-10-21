import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { MessageSquare, Pencil, Plus, Star, Trash2 } from 'lucide-react'
import { useEffect, useState, type FormEvent } from 'react'
import { toast } from 'sonner'
import { errorMessage } from '../api/errors'
import { queryKeys } from '../api/queryKeys'
import { createReview, deleteReview, getReview, listReviews, updateReview } from '../api/reviews'
import type { Review, TargetKind } from '../api/types'
import { getPublicProfile } from '../api/users'
import { useAuth } from '../auth/AuthContext'
import { Avatar } from './ui/Avatar'
import { Button } from './ui/Button'
import { Card, CardBody, CardHeader } from './ui/Card'
import { Alert, EmptyState, ErrorState, LoadingBlock } from './ui/Feedback'
import { Field, Select, Textarea } from './ui/Field'
import { ImageThumb } from './ui/ImageThumb'
import { ImageUploadInput } from './ui/ImageUploadInput'
import { ConfirmDialog, Modal } from './ui/Modal'
import { Pagination } from './ui/Pagination'

const PAGE_SIZE = 5

export function ReviewAuthor({ id, own = false }: { id: string; own?: boolean }) {
  const author = useQuery({ queryKey: queryKeys.profile(id), queryFn: ({ signal }) => getPublicProfile(id, signal), retry: false, staleTime: 300_000 })
  const name = author.data?.username ?? (author.isPending ? 'Đang tải tác giả…' : 'Người dùng')
  return <span className="flex items-center gap-2"><Avatar name={name} url={author.data?.avatar_url} className="size-8 text-xs" /><span className="font-medium text-fg">{name}{own ? ' (bạn)' : ''}</span></span>
}

export function ReviewsCard({ kind, id }: { kind: TargetKind; id: number }) {
  const { claims } = useAuth()
  const queryClient = useQueryClient()
  const [page, setPage] = useState(1)
  const [editing, setEditing] = useState<number | 'new' | null>(null)
  const [deleting, setDeleting] = useState<Review | null>(null)
  const query = { page, size: PAGE_SIZE }
  const reviews = useQuery({ queryKey: queryKeys.reviewList(kind, id, query), queryFn: ({ signal }) => listReviews(kind, id, query, signal) })
  const total = reviews.data?.total ?? 0
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE))
  useEffect(() => { if (reviews.data && page > pageCount) setPage(pageCount) }, [reviews.data, page, pageCount])
  const refresh = async () => {
    await queryClient.invalidateQueries({ queryKey: queryKeys.reviews(kind, id) })
    if (kind === 'stores') await queryClient.invalidateQueries({ queryKey: queryKeys.allStores })
  }
  const remove = useMutation({
    mutationFn: (reviewId: number) => deleteReview(kind, id, reviewId),
    onSuccess: async () => { setDeleting(null); await refresh(); toast.success('Đã xoá đánh giá') },
  })
  return (
    <Card>
      <CardHeader title={`Đánh giá${reviews.data ? ` (${total})` : ''}`} description="Chia sẻ trải nghiệm của bạn. Bạn có thể sửa hoặc xoá đánh giá do mình viết."
        actions={<Button onClick={() => setEditing('new')} icon={<Plus />}>Viết đánh giá</Button>} />
      <CardBody>
        {reviews.isPending ? <LoadingBlock label="Đang tải đánh giá…" /> : reviews.error ? (
          <ErrorState message={errorMessage(reviews.error)} onRetry={() => reviews.refetch()} retrying={reviews.isRefetching} />
        ) : !reviews.data?.items.length ? <EmptyState icon={MessageSquare} title="Chưa có đánh giá" description="Hãy chia sẻ trải nghiệm đầu tiên của bạn." /> : (
          <>
            <ul className="divide-y divide-line">
              {reviews.data.items.map((review) => (
                <li key={review.review_id} className="space-y-3 py-4 first:pt-0">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <ReviewAuthor id={review.user_id} own={review.user_id === claims?.sub} />
                    <span className="flex items-center gap-1 text-sm text-fg" aria-label={`${review.score} trên 5 sao`}><Star className="size-4 fill-current text-warning" aria-hidden />{review.score}/5</span>
                  </div>
                  {review.comment && <p className="whitespace-pre-wrap break-words text-sm text-fg">{review.comment}</p>}
                  {review.images.length > 0 && <ul className="flex flex-wrap gap-2">
                    {review.images.map((url, i) => <li key={url}><a href={url} target="_blank" rel="noreferrer noopener" className="block rounded-tile focus-visible:ring-4 focus-visible:ring-ring/15 focus-visible:outline-none"><ImageThumb src={url} alt={`Ảnh đánh giá ${i + 1}`} className="size-20 rounded-tile ring-1 ring-edge" /></a></li>)}
                  </ul>}
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <time dateTime={review.created_at} className="text-xs text-muted">{new Date(review.created_at).toLocaleString('vi-VN')}</time>
                    {review.user_id === claims?.sub && <div className="flex gap-2">
                      <Button size="sm" icon={<Pencil />} onClick={() => setEditing(review.review_id)}>Sửa đánh giá</Button>
                      <Button size="sm" variant="danger-ghost" icon={<Trash2 />} onClick={() => setDeleting(review)}>Xoá đánh giá</Button>
                    </div>}
                  </div>
                </li>
              ))}
            </ul>
            <Pagination page={Math.min(page, pageCount)} pageCount={pageCount} pageSize={PAGE_SIZE} total={total} onPageChange={setPage} />
          </>
        )}
      </CardBody>
      <Modal open={editing !== null} onClose={() => setEditing(null)} title={editing === 'new' ? 'Viết đánh giá' : 'Sửa đánh giá'} size="md">
        {editing !== null && <ReviewEditor key={editing} kind={kind} id={id} reviewId={editing} onCancel={() => setEditing(null)} onSaved={async () => { setEditing(null); setPage(1); await refresh() }} />}
      </Modal>
      <ConfirmDialog open={!!deleting} title="Xoá đánh giá?" confirmLabel="Xoá đánh giá" loading={remove.isPending}
        error={remove.error ? errorMessage(remove.error) : null} onConfirm={() => deleting && remove.mutate(deleting.review_id)} onClose={() => { setDeleting(null); remove.reset() }}>
        Đánh giá của bạn sẽ bị xoá vĩnh viễn.
      </ConfirmDialog>
    </Card>
  )
}

function ReviewEditor({ kind, id, reviewId, onCancel, onSaved }: { kind: TargetKind; id: number; reviewId: number | 'new'; onCancel(): void; onSaved(): Promise<void> }) {
  const review = useQuery({ queryKey: queryKeys.review(kind, id, typeof reviewId === 'number' ? reviewId : 0), queryFn: ({ signal }) => getReview(kind, id, reviewId as number, signal), enabled: reviewId !== 'new' })
  if (reviewId !== 'new' && review.isPending) return <LoadingBlock label="Đang tải đánh giá…" />
  if (review.error) return <ErrorState message={errorMessage(review.error)} onRetry={() => review.refetch()} retrying={review.isRefetching} />
  return <ReviewForm kind={kind} id={id} review={review.data} onCancel={onCancel} onSaved={onSaved} />
}

function ReviewForm({ kind, id, review, onCancel, onSaved }: { kind: TargetKind; id: number; review?: Review; onCancel(): void; onSaved(): Promise<void> }) {
  const [score, setScore] = useState(review?.score ?? 5)
  const [comment, setComment] = useState(review?.comment ?? '')
  const [images, setImages] = useState(review?.images ?? [])
  const save = useMutation({
    mutationFn: () => {
      const input = { score, comment: comment.trim(), image_urls: images }
      return review ? updateReview(kind, id, review.review_id, input) : createReview(kind, id, input)
    },
    onSuccess: async () => { await onSaved(); toast.success(review ? 'Đã sửa đánh giá' : 'Đã gửi đánh giá') },
  })
  const submit = (event: FormEvent) => { event.preventDefault(); save.mutate() }
  return <form onSubmit={submit} className="space-y-4 pb-3">
    {save.error && <Alert tone="danger">{errorMessage(save.error)}</Alert>}
    <Field id="review-score" label="Điểm đánh giá" required><Select value={score} onChange={(event) => setScore(Number(event.target.value))}>{[5, 4, 3, 2, 1].map((value) => <option key={value} value={value}>{value} sao</option>)}</Select></Field>
    <Field id="review-comment" label="Nội dung" hint={`${comment.length}/1000 ký tự`}><Textarea maxLength={1000} value={comment} onChange={(event) => setComment(event.target.value)} /></Field>
    <Field id="review-images" label="Ảnh món / quán" hint="Không bắt buộc, tối đa 5 ảnh JPEG, PNG hoặc WebP (5MB mỗi ảnh)."><ImageUploadInput id="review-images" value={images} onChange={setImages} max={5} cover={false} disabled={save.isPending} /></Field>
    <div className="flex justify-end gap-2"><Button onClick={onCancel} disabled={save.isPending}>Huỷ</Button><Button type="submit" variant="primary" loading={save.isPending}>Lưu đánh giá</Button></div>
  </form>
}
