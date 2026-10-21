import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ExternalLink, MapPin, Pencil, SearchX, Star, Trash2, UtensilsCrossed } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { errorMessage, isApiError } from '../../api/errors'
import { queryKeys } from '../../api/queryKeys'
import { deleteStore, deleteStoreImage, getStore, listStoreImages, updateStore, uploadStoreImages } from '../../api/stores'
import type { Paginated, Store, UpdateStoreInput } from '../../api/types'
import { ImageGalleryCard } from '../../components/ImageGalleryCard'
import { FavoriteButton } from '../../components/FavoriteButton'
import { ReviewsCard } from '../../components/ReviewsCard'
import { Button, ButtonLink } from '../../components/ui/Button'
import { Card, CardBody, CardHeader } from '../../components/ui/Card'
import { DetailHero, DetailHeroSkeleton } from '../../components/ui/DetailHero'
import { Badge, EmptyState, ErrorState } from '../../components/ui/Feedback'
import { ConfirmDialog } from '../../components/ui/Modal'
import { PageHeader } from '../../components/ui/PageHeader'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { isOvernight, mapsUrl } from '../../lib/format'
import { parsePositiveInt } from '../../lib/validators'
import { StoreForm } from './StoreForm'
import { storeToValues, toUpdateStoreInput } from './storeSchema'
import { OpenBadge, OpeningHours } from './storeStatus'

const back = { to: '/stores', label: 'Quán ăn' }

export function StoreDetailPage() {
  const id = parsePositiveInt(useParams().storeId)
  if (!id) {
    return (
      <>
        <PageHeader back={back} title="Quán ăn" />
        <Card>
          <EmptyState icon={SearchX} title="ID quán không hợp lệ" description="ID quán phải là số nguyên dương." />
        </Card>
      </>
    )
  }
  return <StoreDetail key={id} id={id} />
}

function StoreDetail({ id }: { id: number }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const editing = params.get('edit') === '1'
  const [confirmDelete, setConfirmDelete] = useState(false)
  // quán đã bị xoá: ngừng query để không tải lại (và nhận 404) trong lúc chuyển trang
  const [deleted, setDeleted] = useState(false)

  // mở từ danh sách: dùng luôn dữ liệu quán đã có ở trang danh sách để ảnh bìa hiện ngay khi chuyển trang
  // (ảnh nhỏ "nở" thành ảnh bìa), sau đó tự tải lại nếu dữ liệu đã cũ
  const fromList = () => {
    for (const [key, page] of queryClient.getQueriesData<Paginated<Store>>({ queryKey: queryKeys.storeLists })) {
      const hit = page?.items.find((s) => s.store_id === id)
      if (hit) return { hit, at: queryClient.getQueryState(key)?.dataUpdatedAt }
    }
  }

  const { data: store, error, isPending, refetch, isRefetching } = useQuery({
    queryKey: queryKeys.store(id),
    queryFn: ({ signal }) => getStore(id, signal),
    initialData: () => fromList()?.hit,
    initialDataUpdatedAt: () => fromList()?.at,
    retry: (count, err) => !isApiError(err, 404) && count < 2,
    enabled: !deleted,
  })
  useDocumentTitle(store ? store.name : `Quán #${id}`)

  const setEditing = (on: boolean) =>
    setParams(
      (prev) => {
        const next = new URLSearchParams(prev)
        if (on) next.set('edit', '1')
        else next.delete('edit')
        return next
      },
      { replace: true },
    )

  const update = useMutation({
    mutationFn: (input: UpdateStoreInput) => updateStore(id, input),
    onSuccess: (updated) => {
      queryClient.setQueryData<Store>(queryKeys.store(id), updated)
      void queryClient.invalidateQueries({ queryKey: queryKeys.allStores })
      void queryClient.invalidateQueries({ queryKey: queryKeys.favorites })
      toast.success('Đã lưu thay đổi')
      setEditing(false)
    },
  })

  const remove = useMutation({
    mutationFn: () => deleteStore(id),
    onSuccess: () => {
      setDeleted(true)
      queryClient.removeQueries({ queryKey: queryKeys.store(id) })
      queryClient.removeQueries({ queryKey: queryKeys.menu(id) })
      void queryClient.invalidateQueries({ queryKey: queryKeys.allStores })
      toast.success(`Đã xoá quán “${store?.name ?? `#${id}`}”`)
      navigate('/stores', { replace: true })
    },
  })

  if (isPending) return <DetailHeroSkeleton label="Đang tải quán" />

  if (error || !store) {
    return (
      <>
        <PageHeader back={back} title={`Quán #${id}`} />
        <Card>
          {isApiError(error, 404) ? (
            <EmptyState
              icon={SearchX}
              title={`Không tìm thấy quán #${id}`}
              description="Quán có thể đã bị xoá hoặc ID không đúng."
              action={<ButtonLink to="/stores">Về danh sách quán</ButtonLink>}
            />
          ) : (
            <ErrorState message={errorMessage(error)} onRetry={() => refetch()} retrying={isRefetching} />
          )}
        </Card>
      </>
    )
  }

  return (
    <>
      <DetailHero
        back={back}
        title={store.name}
        image={{ src: store.images?.[0], alt: `Ảnh bìa của ${store.name}` }}
        meta={
          <>
            <Badge className="bg-surface/70 tabular">#{store.store_id}</Badge>
            <OpenBadge store={store} />
          </>
        }
        lede={
          <p className="flex items-start gap-2">
            <MapPin className="mt-1 size-4 shrink-0 text-primary-soft-fg/80" aria-hidden />
            {store.address}
          </p>
        }
        facts={[
          {
            label: 'Giờ mở cửa',
            value: <OpeningHours store={store} />,
            sub: isOvernight(store.open_time, store.close_time) ? 'Mở qua đêm' : undefined,
          },
          store.rating_count
            ? {
                label: 'Đánh giá',
                value: (
                  <span className="inline-flex items-center gap-2">
                    <Star className="size-[0.8em] fill-current text-warning" aria-hidden />
                    {store.rating.toFixed(1)}
                  </span>
                ),
                sub: `${store.rating_count.toLocaleString('vi-VN')} lượt đánh giá`,
              }
            : { label: 'Đánh giá', value: '—', sub: 'Chưa có đánh giá' },
        ]}
        actions={
          !editing && (
            <>
              <FavoriteButton kind="stores" id={id} />
              <ButtonLink to={`/stores/${id}/menu`} variant="primary" icon={<UtensilsCrossed className="size-4" />}>
                Quản lý menu
              </ButtonLink>
              <Button icon={<Pencil />} onClick={() => setEditing(true)}>
                Chỉnh sửa
              </Button>
              <Button variant="danger-ghost" icon={<Trash2 />} onClick={() => setConfirmDelete(true)}>
                Xoá
              </Button>
            </>
          )
        }
      />

      <div className="space-y-6">
        {editing ? (
          <StoreForm
            defaultValues={storeToValues(store)}
            submitLabel="Lưu thay đổi"
            onSubmit={async (values) => {
              const patch = toUpdateStoreInput(values, store)
              if (!Object.keys(patch).length) {
                toast.info('Không có thay đổi nào')
                setEditing(false)
                return
              }
              await update.mutateAsync(patch)
            }}
            onCancel={() => setEditing(false)}
          />
        ) : (
          <Card>
            <CardHeader title="Thông tin quán" />
            <CardBody>
              <dl className="grid gap-x-8 gap-y-5 sm:grid-cols-2">
                <InfoItem label="Số điện thoại">{store.phone || <span className="text-muted">Chưa có</span>}</InfoItem>
                <InfoItem label="Toạ độ">
                  <a
                    href={mapsUrl(store.latitude, store.longitude)}
                    target="_blank"
                    rel="noreferrer noopener"
                    className="inline-flex items-center gap-1.5 tabular hover:underline"
                  >
                    {store.latitude}, {store.longitude}
                    <ExternalLink className="size-3.5 text-muted" aria-hidden />
                  </a>
                </InfoItem>
                <InfoItem label="Google Place ID" wide>
                  {store.place_id ? (
                    <code className="rounded-full bg-subtle px-2.5 py-0.5 font-mono text-[13px] break-all">{store.place_id}</code>
                  ) : (
                    <span className="text-muted">Chưa gắn</span>
                  )}
                </InfoItem>
              </dl>
            </CardBody>
          </Card>
        )}

        <ImageGalleryCard
          owner="Quán"
          ownerName={store.name}
          inputId="new-store-image"
          queryKey={queryKeys.storeImages(id)}
          refreshKey={queryKeys.allStores}
          list={(signal) => listStoreImages(id, signal)}
          upload={(files) => uploadStoreImages(id, files)}
          maxFiles={10}
          remove={(imageId) => deleteStoreImage(id, imageId)}
        />
        {!editing && <ReviewsCard kind="stores" id={id} />}
      </div>

      <ConfirmDialog
        open={confirmDelete}
        title="Xoá quán?"
        confirmLabel="Xoá quán"
        loading={remove.isPending}
        error={remove.error ? errorMessage(remove.error) : null}
        onConfirm={() => remove.mutate()}
        onClose={() => {
          setConfirmDelete(false)
          remove.reset()
        }}
      >
        <p>
          Quán <strong className="text-fg">“{store.name}”</strong> và toàn bộ ảnh của quán sẽ bị xoá vĩnh viễn. Menu của
          quán cũng bị xoá theo. Thao tác này không thể hoàn tác.
        </p>
      </ConfirmDialog>
    </>
  )
}

function InfoItem({ label, wide, children }: { label: string; wide?: boolean; children: ReactNode }) {
  return (
    <div className={wide ? 'sm:col-span-2' : undefined}>
      <dt className="text-[13px] text-muted">{label}</dt>
      <dd className="mt-1 text-[15px] text-fg">{children}</dd>
    </div>
  )
}
