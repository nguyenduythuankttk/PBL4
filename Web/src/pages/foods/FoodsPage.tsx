import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Pencil, Plus, Search, Soup, Trash2 } from 'lucide-react'
import { useEffect, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { errorMessage } from '../../api/errors'
import { deleteFood, listFoods } from '../../api/foods'
import { createHistory } from '../../api/history'
import { queryKeys } from '../../api/queryKeys'
import type { Food } from '../../api/types'
import { Button, ButtonLink } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Badge, EmptyState, ErrorState, LoadingBlock } from '../../components/ui/Feedback'
import { Input } from '../../components/ui/Field'
import { CoverThumb } from '../../components/ui/ImageThumb'
import { ConfirmDialog } from '../../components/ui/Modal'
import { PageHeader } from '../../components/ui/PageHeader'
import { Pagination } from '../../components/ui/Pagination'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { forgetFood } from '../../lib/browserIndex'
import { parsePositiveInt } from '../../lib/validators'

const PAGE_SIZE = 10

export function FoodsPage() {
  useDocumentTitle('Món ăn')
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const q = params.get('q') ?? ''
  const page = parsePositiveInt(params.get('page')) ?? 1
  const [search, setSearch] = useState(q)
  const [toDelete, setToDelete] = useState<Food | null>(null)
  useEffect(() => setSearch(q), [q])
  const query = { q, page, size: PAGE_SIZE }
  const foods = useQuery({
    queryKey: queryKeys.foods(query),
    queryFn: ({ signal }) => listFoods(query, signal),
    placeholderData: keepPreviousData,
  })
  const total = foods.data?.total ?? 0
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE))
  useEffect(() => {
    if (foods.data && !foods.isPlaceholderData && page > pageCount) {
      setParams((prev) => { const next = new URLSearchParams(prev); next.set('page', String(pageCount)); return next }, { replace: true })
    }
  }, [foods.data, foods.isPlaceholderData, page, pageCount, setParams])

  const searchHistory = useMutation({
    mutationFn: createHistory,
    onSuccess: () => { void queryClient.invalidateQueries({ queryKey: queryKeys.history }) },
    onError: (err) => toast.error(`Đã tìm kiếm nhưng chưa lưu được lịch sử: ${errorMessage(err)}`),
  })
  const submitSearch = (event: FormEvent) => {
    event.preventDefault()
    const keyword = search.trim()
    setParams(keyword ? { q: keyword } : {})
    if (keyword) searchHistory.mutate(keyword)
  }
  const remove = useMutation({
    mutationFn: (food: Food) => deleteFood(food.food_id),
    onSuccess: (_, food) => {
      forgetFood(food.food_id)
      queryClient.removeQueries({ queryKey: queryKeys.food(food.food_id) })
      void queryClient.invalidateQueries({ queryKey: queryKeys.foodLists })
      void queryClient.invalidateQueries({ queryKey: queryKeys.allMenus })
      void queryClient.invalidateQueries({ queryKey: queryKeys.favorites })
      toast.success(`Đã xoá món “${food.name}”`)
      setToDelete(null)
    },
  })

  return (
    <>
      <PageHeader size="display" title="Món ăn" count={foods.data ? total : undefined}
        description="Quản lý thông tin món, từ khoá tìm kiếm và ảnh dùng cho ứng dụng."
        actions={<ButtonLink to="/foods/new" variant="primary" icon={<Plus />}>Thêm món</ButtonLink>} />
      <Card>
        <form onSubmit={submitSearch} className="flex flex-col gap-3 p-4 sm:flex-row sm:px-6 sm:py-5">
          <div className="relative min-w-0 flex-1 sm:max-w-md">
            <Search className="pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted" aria-hidden />
            <Input type="search" value={search} onChange={(event) => setSearch(event.target.value)} maxLength={255}
              placeholder="Tìm theo tên, label, từ khoá…" aria-label="Tìm món" className="pl-10" />
          </div>
          <Button type="submit" loading={foods.isFetching && !foods.isPending}>Tìm kiếm</Button>
          {q && <Button onClick={() => { setSearch(''); setParams({}) }}>Xoá bộ lọc</Button>}
        </form>
        {foods.isPending ? <LoadingBlock label="Đang tải danh sách món…" /> : foods.error ? (
          <ErrorState message={errorMessage(foods.error)} onRetry={() => foods.refetch()} retrying={foods.isRefetching} />
        ) : !foods.data?.items.length ? (
          <EmptyState icon={Soup} title={q ? 'Không có món phù hợp' : 'Chưa có món nào'}
            description={q ? `Không tìm thấy món khớp với “${q}”.` : 'Thêm món đầu tiên để bắt đầu quản lý.'}
            action={!q && <ButtonLink to="/foods/new" variant="primary">Thêm món</ButtonLink>} />
        ) : (
          <div aria-busy={foods.isFetching} className={foods.isPlaceholderData ? 'opacity-60' : undefined}>
            <ul className="stagger divide-y divide-line">
              {foods.data.items.map((food) => (
                <li key={food.food_id} className="flex flex-wrap items-center gap-3 p-4 sm:px-6">
                  <CoverThumb to={`/foods/${food.food_id}`} src={food.images?.[0]} alt={food.name} className="size-16 shrink-0 rounded-2xl" />
                  <div className="min-w-0 flex-1">
                    <Link to={`/foods/${food.food_id}`} className="font-display text-base font-bold text-fg hover:underline">{food.name}</Link>
                    <p className="mt-0.5 break-words text-xs text-muted">#{food.food_id} · {food.label}</p>
                    <div className="mt-2 flex flex-wrap gap-1">{food.search_key?.slice(0, 3).map((word) => <Badge key={word}>{word}</Badge>)}</div>
                  </div>
                  <div className="flex w-full justify-end gap-2 sm:w-auto">
                    <ButtonLink to={`/foods/${food.food_id}`} size="sm">Chi tiết</ButtonLink>
                    <ButtonLink to={`/foods/${food.food_id}?edit=1`} size="sm" icon={<Pencil />}>Sửa</ButtonLink>
                    <Button size="sm" variant="danger-ghost" icon={<Trash2 />} onClick={() => setToDelete(food)}>Xoá</Button>
                  </div>
                </li>
              ))}
            </ul>
            <div className="border-t border-line px-5 py-4 sm:px-6">
              <Pagination page={Math.min(page, pageCount)} pageCount={pageCount} total={total} pageSize={PAGE_SIZE}
                onPageChange={(value) => setParams(q ? { q, page: String(value) } : { page: String(value) })} />
            </div>
          </div>
        )}
      </Card>
      <ConfirmDialog open={!!toDelete} title="Xoá món ăn?" confirmLabel="Xoá món" loading={remove.isPending}
        error={remove.error ? errorMessage(remove.error) : null} onConfirm={() => toDelete && remove.mutate(toDelete)}
        onClose={() => { setToDelete(null); remove.reset() }}>
        Món “{toDelete?.name}”, các ảnh và các dòng menu của món sẽ bị xoá vĩnh viễn.
      </ConfirmDialog>
    </>
  )
}
