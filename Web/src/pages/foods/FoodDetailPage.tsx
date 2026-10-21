import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Pencil, SearchX, Trash2 } from 'lucide-react'
import { useEffect, useState, type ReactNode } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { errorMessage, isApiError } from '../../api/errors'
import { deleteFood, deleteFoodImage, getFood, listFoodImages, updateFood, uploadFoodImage } from '../../api/foods'
import { queryKeys } from '../../api/queryKeys'
import type { Food } from '../../api/types'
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
import { forgetFood, rememberFood } from '../../lib/browserIndex'
import { parsePositiveInt } from '../../lib/validators'
import { FoodForm } from './FoodForm'
import { foodToValues, toUpdateInput } from './foodSchema'

const back = { to: '/foods', label: 'Món ăn' }

export function FoodDetailPage() {
  const id = parsePositiveInt(useParams().foodId)
  if (!id) {
    return (
      <>
        <PageHeader back={back} title="Món ăn" />
        <Card>
          <EmptyState icon={SearchX} title="ID món không hợp lệ" description="ID món phải là số nguyên dương." />
        </Card>
      </>
    )
  }
  return <FoodDetail key={id} id={id} />
}

function FoodDetail({ id }: { id: number }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const editing = params.get('edit') === '1'
  const [confirmDelete, setConfirmDelete] = useState(false)
  // món đã bị xoá: ngừng query để không tải lại (và nhận 404) trong lúc chuyển trang
  const [deleted, setDeleted] = useState(false)

  const { data: food, error, isPending, refetch, isRefetching } = useQuery({
    queryKey: queryKeys.food(id),
    queryFn: ({ signal }) => getFood(id, signal),
    retry: (count, err) => !isApiError(err, 404) && count < 2,
    enabled: !deleted,
  })
  useDocumentTitle(food ? food.name : `Món #${id}`)

  const notFound = isApiError(error, 404)
  useEffect(() => {
    if (food) rememberFood(id)
    else if (notFound) forgetFood(id)
  }, [food, notFound, id])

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
    mutationFn: (input: Parameters<typeof updateFood>[1]) => updateFood(id, input),
    onSuccess: (updated) => {
      queryClient.setQueryData<Food>(queryKeys.food(id), updated)
      void queryClient.invalidateQueries({ queryKey: queryKeys.foodLists })
      void queryClient.invalidateQueries({ queryKey: queryKeys.allMenus })
      toast.success('Đã lưu thay đổi')
      setEditing(false)
    },
  })

  const remove = useMutation({
    mutationFn: () => deleteFood(id),
    onSuccess: () => {
      setDeleted(true)
      forgetFood(id)
      queryClient.removeQueries({ queryKey: queryKeys.food(id) })
      void queryClient.invalidateQueries({ queryKey: queryKeys.foodLists })
      void queryClient.invalidateQueries({ queryKey: queryKeys.favorites })
      void queryClient.invalidateQueries({ queryKey: queryKeys.allMenus })
      toast.success(`Đã xoá món “${food?.name ?? `#${id}`}”`)
      navigate('/foods', { replace: true })
    },
  })

  if (isPending) return <DetailHeroSkeleton label="Đang tải món ăn" />

  if (error || !food) {
    return (
      <>
        <PageHeader back={back} title={`Món #${id}`} />
        <Card>
          {notFound ? (
            <EmptyState
              icon={SearchX}
              title={`Không tìm thấy món #${id}`}
              description="Món có thể đã bị xoá hoặc ID không đúng."
              action={<ButtonLink to="/foods">Về danh sách món</ButtonLink>}
            />
          ) : (
            <ErrorState message={errorMessage(error)} onRetry={() => refetch()} retrying={isRefetching} />
          )}
        </Card>
      </>
    )
  }

  const keywordCount = food.search_key?.length ?? 0
  const imageCount = food.images?.length ?? 0

  return (
    <>
      <DetailHero
        back={back}
        title={food.name}
        image={{ src: food.images?.[0], alt: `Ảnh bìa của ${food.name}` }}
        meta={
          <>
            <Badge tone="neutral" className="bg-surface/70 tabular">
              #{food.food_id}
            </Badge>
            <Badge tone="primary" className="bg-surface/70 font-mono">
              {food.label}
            </Badge>
          </>
        }
        lede={food.description?.trim() ? <p className="line-clamp-3 whitespace-pre-line">{food.description}</p> : undefined}
        facts={[
          { label: 'Từ khoá tìm kiếm', value: keywordCount, sub: keywordCount ? undefined : 'Chưa có từ khoá' },
          { label: 'Ảnh', value: imageCount, sub: imageCount ? 'Ảnh đầu tiên là ảnh bìa' : 'Chưa có ảnh' },
        ]}
        actions={
          !editing && (
            <>
              <FavoriteButton kind="foods" id={id} />
              <Button icon={<Pencil />} onClick={() => setEditing(true)}>
                Chỉnh sửa
              </Button>
              <Button variant="danger-ghost" icon={<Trash2 />} onClick={() => setConfirmDelete(true)}>
                Xoá món
              </Button>
            </>
          )
        }
      />

      <div className="space-y-6">
        {editing ? (
          <Card>
            <CardHeader title="Chỉnh sửa thông tin món" />
            <CardBody>
              <FoodForm
                defaultValues={foodToValues(food)}
                submitLabel="Lưu thay đổi"
                onSubmit={async (values) => {
                  const patch = toUpdateInput(values, food)
                  if (!Object.keys(patch).length) {
                    toast.info('Không có thay đổi nào')
                    setEditing(false)
                    return
                  }
                  await update.mutateAsync(patch)
                }}
                onCancel={() => setEditing(false)}
              />
            </CardBody>
          </Card>
        ) : (
          <Card>
            <CardHeader title="Thông tin món" />
            <CardBody>
              <dl className="grid gap-x-8 gap-y-5 sm:grid-cols-2">
                <InfoItem label="Tên món">{food.name}</InfoItem>
                <InfoItem label="Label">
                  <code className="rounded-full bg-subtle px-2.5 py-0.5 font-mono text-[13px]">{food.label}</code>
                </InfoItem>
                <InfoItem label="Kích cỡ">{food.sizes?.join(', ') || 'Chưa có'}</InfoItem>
                <InfoItem label="Từ khoá tìm kiếm" wide>
                  {food.search_key?.length ? (
                    <div className="flex flex-wrap gap-1.5">
                      {food.search_key.map((k) => (
                        <Badge key={k}>{k}</Badge>
                      ))}
                    </div>
                  ) : (
                    <span className="text-muted">Chưa có</span>
                  )}
                </InfoItem>
                <InfoItem label="Mô tả" wide>
                  {food.description?.trim() ? (
                    <p className="whitespace-pre-line">{food.description}</p>
                  ) : (
                    <span className="text-muted">Chưa có mô tả</span>
                  )}
                </InfoItem>
              </dl>
            </CardBody>
          </Card>
        )}

        <ImageGalleryCard
          owner="Món"
          ownerName={food.name}
          inputId="new-food-image"
          queryKey={queryKeys.foodImages(food.food_id)}
          refreshKey={queryKeys.food(food.food_id)}
          extraRefreshKeys={[queryKeys.foodLists]}
          minimumImages={1}
          list={(signal) => listFoodImages(food.food_id, signal)}
          upload={async (files) => {
            // tuần tự để server xếp thứ tự và ảnh bìa đúng
            const created = []
            for (const file of files) created.push(await uploadFoodImage(food.food_id, file))
            return created
          }}
          maxFiles={10}
          remove={(imageId) => deleteFoodImage(food.food_id, imageId)}
        />
        {!editing && <ReviewsCard kind="foods" id={id} />}
      </div>

      <ConfirmDialog
        open={confirmDelete}
        title="Xoá món ăn?"
        confirmLabel="Xoá món"
        loading={remove.isPending}
        error={remove.error ? errorMessage(remove.error) : null}
        onConfirm={() => remove.mutate()}
        onClose={() => {
          setConfirmDelete(false)
          remove.reset()
        }}
      >
        <p>
          Món <strong className="text-fg">“{food.name}”</strong> và toàn bộ ảnh của món sẽ bị xoá vĩnh viễn. Món cũng
          bị xoá khỏi menu của mọi quán.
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
