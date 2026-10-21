import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { MapPin, Pencil, Plus, Search, Store as StoreIcon, Trash2, UtensilsCrossed } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { toast } from 'sonner'
import { errorMessage } from '../../api/errors'
import { queryKeys } from '../../api/queryKeys'
import { deleteStore, listStores } from '../../api/stores'
import type { Store } from '../../api/types'
import { Button, ButtonLink } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { EmptyState, ErrorState, Skeleton, Spinner } from '../../components/ui/Feedback'
import { Input } from '../../components/ui/Field'
import { CoverThumb } from '../../components/ui/ImageThumb'
import { ConfirmDialog } from '../../components/ui/Modal'
import { PageHeader } from '../../components/ui/PageHeader'
import { Pagination } from '../../components/ui/Pagination'
import { useDebouncedValue } from '../../hooks/useDebouncedValue'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { parsePositiveInt } from '../../lib/validators'
import { OpenBadge, OpeningHours, Rating } from './storeStatus'
import { StoreSuggestions } from './StoreSuggestions'

const PAGE_SIZE = 10 // backend cho tối đa 30

export function StoresPage() {
  useDocumentTitle('Quán ăn')
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  // q và page nằm trên URL: quay lại từ trang chi tiết vẫn giữ đúng trang / từ khoá
  const [params, setParams] = useSearchParams()
  const q = params.get('q') ?? ''
  const page = parsePositiveInt(params.get('page')) ?? 1
  const [search, setSearch] = useState(q)
  const debounced = useDebouncedValue(search.trim(), 350)
  const [toDelete, setToDelete] = useState<Store | null>(null)

  useEffect(() => {
    if (debounced === q) return
    setParams(
      (prev) => {
        const next = new URLSearchParams(prev)
        if (debounced) next.set('q', debounced)
        else next.delete('q')
        next.delete('page') // từ khoá mới thì về trang 1
        return next
      },
      { replace: true },
    )
  }, [debounced, q, setParams])

  const setPage = useCallback(
    (p: number) =>
      setParams((prev) => {
        const next = new URLSearchParams(prev)
        if (p > 1) next.set('page', String(p))
        else next.delete('page')
        return next
      }),
    [setParams],
  )

  const query = { q: q || undefined, page, size: PAGE_SIZE }
  const { data, error, isPending, isFetching, isPlaceholderData, refetch, isRefetching } = useQuery({
    queryKey: queryKeys.stores(query),
    queryFn: ({ signal }) => listStores(query, signal),
    placeholderData: keepPreviousData, // giữ trang cũ trong lúc tải trang mới
  })

  const total = data?.total ?? 0
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE))
  // xoá quán cuối của trang cuối: lùi về trang trước
  useEffect(() => {
    if (data && !isPlaceholderData && page > pageCount) setPage(pageCount)
  }, [data, isPlaceholderData, page, pageCount, setPage])

  const remove = useMutation({
    mutationFn: (store: Store) => deleteStore(store.store_id),
    onSuccess: (_, store) => {
      queryClient.removeQueries({ queryKey: queryKeys.store(store.store_id) })
      queryClient.removeQueries({ queryKey: queryKeys.menu(store.store_id) })
      void queryClient.invalidateQueries({ queryKey: queryKeys.allStores })
      toast.success(`Đã xoá quán “${store.name}”`)
      setToDelete(null)
    },
  })

  const items = data?.items ?? []

  return (
    <>
      <PageHeader
        size="display"
        title="Quán ăn & menu"
        count={data ? total : undefined}
        description="Quản lý thông tin quán, ảnh, giờ mở cửa và menu của từng quán."
        actions={
          <ButtonLink to="/stores/new" variant="primary" icon={<Plus className="size-4" />}>
            Thêm quán
          </ButtonLink>
        }
      />

      <StoreSuggestions />

      <Card>
        <div className="flex flex-col gap-3 p-4 sm:px-6 sm:py-5 sm:flex-row sm:items-center sm:justify-between">
          <div className="relative w-full sm:max-w-sm">
            <Search className="pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted" aria-hidden />
            <Input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm theo tên hoặc địa chỉ…"
              aria-label="Tìm quán"
              className="pl-10"
            />
          </div>
          <p className="flex items-center gap-2 text-sm text-muted" aria-live="polite">
            {isFetching && !isPending && <Spinner className="size-4" label="Đang tải" />}
            {data && <span className="sr-only">{`${total} quán`}</span>}
          </p>
        </div>

        {isPending ? (
          <ul className="divide-y divide-line" aria-busy="true" aria-label="Đang tải danh sách quán">
            {Array.from({ length: 5 }, (_, i) => (
              <li key={i} className="flex items-center gap-3 p-4">
                <Skeleton className="size-14 rounded-2xl" />
                <div className="flex-1 space-y-2">
                  <Skeleton className="h-4 w-48" />
                  <Skeleton className="h-3 w-72 max-w-full" />
                </div>
              </li>
            ))}
          </ul>
        ) : error ? (
          <ErrorState message={errorMessage(error)} onRetry={() => refetch()} retrying={isRefetching} />
        ) : items.length === 0 ? (
          q ? (
            <EmptyState
              icon={Search}
              title="Không có quán phù hợp"
              description={`Không tìm thấy quán nào có tên hoặc địa chỉ chứa “${q}”.`}
              action={<Button onClick={() => setSearch('')}>Xoá từ khoá</Button>}
            />
          ) : (
            <EmptyState
              icon={StoreIcon}
              title="Chưa có quán nào"
              description="Thêm quán đầu tiên để bắt đầu xây dựng menu."
              action={
                <ButtonLink to="/stores/new" variant="primary" icon={<Plus className="size-4" />}>
                  Thêm quán
                </ButtonLink>
              }
            />
          )
        ) : (
          <div className={isPlaceholderData ? 'opacity-60 transition-opacity' : undefined}>
            {/* bảng cho màn hình vừa và lớn */}
            <div className="hidden overflow-x-auto md:block">
              <table className="w-full text-left text-sm [&_td:first-child]:pl-6 [&_td:last-child]:pr-6 [&_th:first-child]:pl-6 [&_th:last-child]:pr-6">
                <thead className="border-b border-line text-[13px] whitespace-nowrap text-muted">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Quán</th>
                    <th scope="col" className="px-4 py-3 font-medium">Giờ mở cửa</th>
                    <th scope="col" className="px-4 py-3 font-medium">Đánh giá</th>
                    <th scope="col" className="px-4 py-3"><span className="sr-only">Thao tác</span></th>
                  </tr>
                </thead>
                <tbody className="stagger divide-y divide-line">
                  {items.map((s) => (
                    <tr key={s.store_id} className="transition-colors duration-200 hover:bg-subtle/45">
                      {/* w-full max-w-0: cột tên chiếm phần còn lại, tên dài bị cắt (truncate) thay vì kéo giãn bảng; min-w-44 để không bị bóp quá hẹp */}
                      <td className="w-full max-w-0 min-w-44 px-4 py-3">
                        <Link to={`/stores/${s.store_id}`} viewTransition className="flex items-center gap-3">
                          <CoverThumb to={`/stores/${s.store_id}`} src={s.images?.[0]} alt={s.name} className="size-14 shrink-0 rounded-2xl" />
                          <span className="min-w-0">
                            <span className="flex items-center gap-2">
                              <span className="truncate font-display text-base font-bold text-fg hover:underline">{s.name}</span>
                              <span className="text-xs text-muted tabular">#{s.store_id}</span>
                            </span>
                            <span className="mt-0.5 line-clamp-1 text-xs text-muted">{s.address}</span>
                          </span>
                        </Link>
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        <div className="flex flex-col items-start gap-1">
                          <OpeningHours store={s} />
                          <OpenBadge store={s} />
                        </div>
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">
                        <Rating store={s} />
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex justify-end gap-1">
                          <ButtonLink to={`/stores/${s.store_id}/menu`} size="sm" icon={<UtensilsCrossed className="size-4" />}>
                            Menu
                          </ButtonLink>
                          <Button
                            variant="ghost"
                            size="icon-sm"
                            onClick={() => navigate(`/stores/${s.store_id}?edit=1`, { viewTransition: true })}
                            aria-label={`Sửa ${s.name}`}
                            title="Sửa"
                          >
                            <Pencil />
                          </Button>
                          <Button
                            variant="danger-ghost"
                            size="icon-sm"
                            onClick={() => setToDelete(s)}
                            aria-label={`Xoá ${s.name}`}
                            title="Xoá quán"
                          >
                            <Trash2 />
                          </Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* thẻ cho điện thoại */}
            <ul className="stagger divide-y divide-line md:hidden">
              {items.map((s) => (
                <li key={s.store_id} className="p-4">
                  <div className="flex gap-3">
                    <CoverThumb to={`/stores/${s.store_id}`} src={s.images?.[0]} alt={s.name} className="size-16 shrink-0 rounded-2xl" />
                    <div className="min-w-0 flex-1">
                      <Link to={`/stores/${s.store_id}`} viewTransition className="line-clamp-2 font-display text-base font-bold text-fg">
                        {s.name}
                      </Link>
                      <p className="mt-1 flex items-start gap-1 text-xs text-muted">
                        <MapPin className="mt-px size-3.5 shrink-0" aria-hidden />
                        <span className="line-clamp-2">{s.address}</span>
                      </p>
                      <div className="mt-2 flex flex-wrap items-center gap-2 text-xs">
                        <OpeningHours store={s} />
                        <OpenBadge store={s} />
                      </div>
                    </div>
                  </div>
                  <div className="mt-3 flex flex-wrap gap-2">
                    <ButtonLink to={`/stores/${s.store_id}/menu`} size="sm" variant="primary">
                      Menu
                    </ButtonLink>
                    <ButtonLink to={`/stores/${s.store_id}`} size="sm">
                      Chi tiết
                    </ButtonLink>
                    <Button size="sm" variant="danger-ghost" onClick={() => setToDelete(s)}>
                      Xoá
                    </Button>
                  </div>
                </li>
              ))}
            </ul>

            <div className="border-t border-line px-5 py-4 sm:px-6">
              <Pagination
                page={Math.min(page, pageCount)}
                pageCount={pageCount}
                total={total}
                pageSize={PAGE_SIZE}
                onPageChange={setPage}
              />
            </div>
          </div>
        )}
      </Card>

      <ConfirmDialog
        open={!!toDelete}
        title="Xoá quán?"
        confirmLabel="Xoá quán"
        loading={remove.isPending}
        error={remove.error ? errorMessage(remove.error) : null}
        onConfirm={() => toDelete && remove.mutate(toDelete)}
        onClose={() => {
          setToDelete(null)
          remove.reset()
        }}
      >
        <p>
          Quán <strong className="text-fg">“{toDelete?.name}”</strong> và toàn bộ ảnh của quán sẽ bị xoá vĩnh viễn. Menu
          của quán cũng bị xoá theo.
        </p>
      </ConfirmDialog>
    </>
  )
}
