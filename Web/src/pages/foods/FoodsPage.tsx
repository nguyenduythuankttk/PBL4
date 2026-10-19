import { useMutation, useQueries, useQueryClient } from '@tanstack/react-query'
import { Eye, EyeOff, Pencil, Plus, Search, Soup, Trash2 } from 'lucide-react'
import { useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { toast } from 'sonner'
import { errorMessage, isApiError } from '../../api/errors'
import { deleteFood, getFood } from '../../api/foods'
import { queryKeys } from '../../api/queryKeys'
import type { Food } from '../../api/types'
import { Button, ButtonLink } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Alert, Badge, EmptyState, Skeleton } from '../../components/ui/Feedback'
import { Input } from '../../components/ui/Field'
import { CoverThumb } from '../../components/ui/ImageThumb'
import { ConfirmDialog } from '../../components/ui/Modal'
import { PageHeader } from '../../components/ui/PageHeader'
import { Pagination } from '../../components/ui/Pagination'
import { useClientPagination } from '../../hooks/useClientPagination'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { forgetFood, recentFoodIds } from '../../lib/browserIndex'
import { useLocalStore } from '../../lib/localStore'
import { parsePositiveInt } from '../../lib/validators'

interface Row {
  id: number
  food?: Food
  loading: boolean
  error?: string
}

function matches(food: Food, q: string) {
  const text = [food.name, food.label, String(food.food_id), ...(food.search_key ?? [])].join(' ').toLowerCase()
  return text.includes(q)
}

function KeywordList({ keys }: { keys: string[] | null }) {
  const list = keys ?? []
  if (!list.length) return <span className="text-muted">—</span>
  return (
    <div className="flex flex-wrap gap-1">
      {list.slice(0, 3).map((k) => (
        <Badge key={k}>{k}</Badge>
      ))}
      {list.length > 3 && <Badge tone="neutral">+{list.length - 3}</Badge>}
    </div>
  )
}

export function FoodsPage() {
  useDocumentTitle('Món ăn')
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const ids = useLocalStore(recentFoodIds)
  const [search, setSearch] = useState('')
  const [lookup, setLookup] = useState('')
  const [lookupError, setLookupError] = useState<string | null>(null)
  const [toDelete, setToDelete] = useState<Food | null>(null)

  // Mỗi món tải bằng GET /foods/:id (backend chưa có API danh sách)
  const results = useQueries({
    queries: ids.map((id) => ({
      queryKey: queryKeys.food(id),
      queryFn: ({ signal }) => getFood(id, signal),
      staleTime: 60_000,
      retry: (count: number, err: Error) => !isApiError(err, 404) && count < 1,
    })),
  })

  // Món đã bị xoá ở nơi khác: bỏ khỏi danh sách
  const missing = results.flatMap((r, i) => (isApiError(r.error, 404) ? [ids[i]] : [])).join(',')
  useEffect(() => {
    if (!missing) return
    missing.split(',').forEach((id) => forgetFood(Number(id)))
  }, [missing])

  const rows: Row[] = ids.map((id, i) => ({
    id,
    food: results[i]?.data,
    loading: !!results[i]?.isPending,
    error: results[i]?.error && !isApiError(results[i].error, 404) ? errorMessage(results[i].error) : undefined,
  }))

  const q = search.trim().toLowerCase()
  const filtered = q ? rows.filter((r) => r.food && matches(r.food, q)) : rows
  const { page, pageCount, pageItems, total, pageSize, setPage } = useClientPagination(filtered, 10)

  const remove = useMutation({
    mutationFn: (food: Food) => deleteFood(food.food_id),
    onSuccess: (_, food) => {
      forgetFood(food.food_id)
      queryClient.removeQueries({ queryKey: queryKeys.food(food.food_id) })
      void queryClient.invalidateQueries({ queryKey: queryKeys.allMenus })
      toast.success(`Đã xoá món “${food.name}”`)
      setToDelete(null)
    },
  })

  const onLookup = (e: FormEvent) => {
    e.preventDefault()
    const id = parsePositiveInt(lookup)
    if (!id) return setLookupError('Nhập ID món là số nguyên dương')
    navigate(`/foods/${id}`, { viewTransition: true })
  }

  return (
    <>
      <PageHeader
        size="display"
        title="Món ăn"
        count={ids.length}
        description="Quản lý thông tin món, từ khoá tìm kiếm và ảnh dùng cho ứng dụng."
        actions={
          <ButtonLink to="/foods/new" variant="primary" icon={<Plus className="size-4" />}>
            Thêm món
          </ButtonLink>
        }
      />

      <Alert tone="info" title="Danh sách món lưu trên trình duyệt này" className="mb-5">
        Backend chưa có API lấy danh sách món (<code className="font-mono text-xs">GET /foods</code>). Bảng dưới gồm
        các món bạn đã tạo hoặc mở trên trình duyệt này; dữ liệu từng món vẫn được tải trực tiếp từ{' '}
        <code className="font-mono text-xs">GET /foods/:id</code>. Món khác: tra cứu theo ID.
      </Alert>

      <Card>
        <div className="flex flex-col gap-3 p-4 sm:px-6 sm:py-5 md:flex-row md:items-start md:justify-between">
          <div className="relative w-full md:max-w-xs">
            <Search className="pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted" aria-hidden />
            <Input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Tìm theo tên, label, từ khoá…"
              aria-label="Tìm món"
              className="pl-10"
            />
          </div>
          <form onSubmit={onLookup} className="flex w-full flex-col gap-1 md:w-auto" noValidate>
            <div className="flex gap-2">
              <Input
                value={lookup}
                onChange={(e) => {
                  setLookup(e.target.value)
                  setLookupError(null)
                }}
                inputMode="numeric"
                placeholder="ID món"
                aria-label="Tra cứu món theo ID"
                invalid={!!lookupError}
                aria-describedby={lookupError ? 'lookup-error' : undefined}
                className="md:w-32"
              />
              <Button type="submit">Tra cứu</Button>
            </div>
            {lookupError && (
              <p id="lookup-error" className="text-xs font-medium text-danger" role="alert">
                {lookupError}
              </p>
            )}
          </form>
        </div>

        {ids.length === 0 ? (
          <EmptyState
            icon={Soup}
            title="Chưa có món nào trong danh sách"
            description="Tạo món mới hoặc tra cứu một món theo ID để quản lý."
            action={
              <ButtonLink to="/foods/new" variant="primary" icon={<Plus className="size-4" />}>
                Thêm món
              </ButtonLink>
            }
          />
        ) : filtered.length === 0 ? (
          <EmptyState
            icon={Search}
            title="Không có món phù hợp"
            description={`Không tìm thấy món nào khớp với “${search.trim()}”.`}
            action={<Button onClick={() => setSearch('')}>Xoá bộ lọc</Button>}
          />
        ) : (
          <>
            {/* Bảng cho màn hình vừa và lớn */}
            <div className="hidden overflow-x-auto md:block">
              <table className="w-full text-left text-sm [&_td:first-child]:pl-6 [&_td:last-child]:pr-6 [&_th:first-child]:pl-6 [&_th:last-child]:pr-6">
                <thead className="border-b border-line text-[13px] whitespace-nowrap text-muted">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Món
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Label
                    </th>
                    <th scope="col" className="px-4 py-3 font-medium">
                      Từ khoá
                    </th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">
                      Ảnh
                    </th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">
                      <span className="sr-only">Thao tác</span>
                    </th>
                  </tr>
                </thead>
                <tbody className="stagger divide-y divide-line">
                  {pageItems.map((row) => (
                    <tr key={row.id} className="transition-colors duration-200 hover:bg-subtle/45">
                      {row.food ? (
                        <>
                          {/* w-full max-w-0: cột tên chiếm phần còn lại, tên dài bị cắt (truncate) thay vì kéo giãn bảng; min-w-40 để không bị bóp quá hẹp */}
                          <td className="w-full max-w-0 min-w-40 px-4 py-3">
                            <Link to={`/foods/${row.id}`} viewTransition className="flex items-center gap-3 rounded-2xl">
                              <CoverThumb
                                to={`/foods/${row.id}`}
                                src={row.food.images?.[0]}
                                alt={row.food.name}
                                className="size-14 shrink-0 rounded-2xl"
                              />
                              <span className="min-w-0">
                                <span className="block truncate font-display text-base font-bold text-fg hover:underline">{row.food.name}</span>
                                <span className="text-xs text-muted tabular">#{row.id}</span>
                              </span>
                            </Link>
                          </td>
                          <td className="px-4 py-3">
                            <code className="rounded-full bg-subtle px-2 py-0.5 font-mono text-xs">{row.food.label}</code>
                          </td>
                          <td className="max-w-xs min-w-40 px-4 py-3">
                            <KeywordList keys={row.food.search_key} />
                          </td>
                          <td className="px-4 py-3 text-right text-muted tabular">{row.food.images?.length ?? 0}</td>
                          <td className="px-4 py-3">
                            <RowActions
                              food={row.food}
                              onEdit={() => navigate(`/foods/${row.id}?edit=1`, { viewTransition: true })}
                              onDelete={() => setToDelete(row.food!)}
                            />
                          </td>
                        </>
                      ) : (
                        <PendingCells row={row} />
                      )}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Thẻ cho điện thoại */}
            <ul className="stagger divide-y divide-line md:hidden">
              {pageItems.map((row) => (
                <li key={row.id} className="p-4">
                  {row.food ? (
                    <div className="flex gap-3">
                      <CoverThumb to={`/foods/${row.id}`} src={row.food.images?.[0]} alt={row.food.name} className="size-16 shrink-0 rounded-2xl" />
                      <div className="min-w-0 flex-1">
                        <Link to={`/foods/${row.id}`} viewTransition className="block truncate font-display text-base font-bold text-fg">
                          {row.food.name}
                        </Link>
                        <p className="mt-0.5 flex items-center gap-2 text-xs text-muted">
                          <span className="tabular">#{row.id}</span>
                          <code className="truncate font-mono">{row.food.label}</code>
                        </p>
                        <div className="mt-2">
                          <KeywordList keys={row.food.search_key} />
                        </div>
                        <div className="mt-3 flex flex-wrap gap-2">
                          <ButtonLink to={`/foods/${row.id}`} size="sm">
                            Xem
                          </ButtonLink>
                          <ButtonLink to={`/foods/${row.id}?edit=1`} size="sm">
                            Sửa
                          </ButtonLink>
                          <Button size="sm" variant="danger-ghost" onClick={() => setToDelete(row.food!)}>
                            Xoá
                          </Button>
                        </div>
                      </div>
                    </div>
                  ) : row.loading ? (
                    <div className="flex gap-3">
                      <Skeleton className="size-16 rounded-2xl" />
                      <div className="flex-1 space-y-2 py-1">
                        <Skeleton className="h-4 w-2/3" />
                        <Skeleton className="h-3 w-1/3" />
                      </div>
                    </div>
                  ) : (
                    <RowError row={row} />
                  )}
                </li>
              ))}
            </ul>

            <div className="border-t border-line px-5 py-4 sm:px-6">
              <Pagination page={page} pageCount={pageCount} total={total} pageSize={pageSize} onPageChange={setPage} />
            </div>
          </>
        )}
      </Card>

      <ConfirmDialog
        open={!!toDelete}
        title="Xoá món ăn?"
        confirmLabel="Xoá món"
        loading={remove.isPending}
        error={remove.error ? errorMessage(remove.error) : null}
        onConfirm={() => toDelete && remove.mutate(toDelete)}
        onClose={() => {
          setToDelete(null)
          remove.reset()
        }}
      >
        <p>
          Món <strong className="text-fg">“{toDelete?.name}”</strong> và toàn bộ ảnh của món sẽ bị xoá vĩnh viễn. Món
          cũng bị xoá khỏi menu của mọi quán.
        </p>
      </ConfirmDialog>
    </>
  )
}

function RowActions({ food, onEdit, onDelete }: { food: Food; onEdit(): void; onDelete(): void }) {
  return (
    <div className="flex justify-end gap-1">
      <ButtonLink to={`/foods/${food.food_id}`} variant="ghost" size="icon-sm" aria-label={`Xem ${food.name}`} title="Xem">
        <Eye />
      </ButtonLink>
      <Button variant="ghost" size="icon-sm" onClick={onEdit} aria-label={`Sửa ${food.name}`} title="Sửa">
        <Pencil />
      </Button>
      <Button variant="ghost" size="icon-sm" onClick={() => forgetFood(food.food_id)} aria-label={`Ẩn ${food.name} khỏi danh sách`} title="Ẩn khỏi danh sách (không xoá món)">
        <EyeOff />
      </Button>
      <Button variant="danger-ghost" size="icon-sm" onClick={onDelete} aria-label={`Xoá ${food.name}`} title="Xoá món">
        <Trash2 />
      </Button>
    </div>
  )
}

function PendingCells({ row }: { row: Row }) {
  if (row.loading) {
    return (
      <>
        <td className="px-4 py-3">
          <div className="flex items-center gap-3">
            <Skeleton className="size-14 rounded-2xl" />
            <Skeleton className="h-4 w-32" />
          </div>
        </td>
        <td className="px-4 py-3">
          <Skeleton className="h-4 w-20" />
        </td>
        <td className="px-4 py-3">
          <Skeleton className="h-4 w-28" />
        </td>
        <td className="px-4 py-3" />
        <td className="px-4 py-3" />
      </>
    )
  }
  return (
    <td colSpan={5} className="px-4 py-3">
      <RowError row={row} />
    </td>
  )
}

function RowError({ row }: { row: Row }) {
  return (
    <div className="flex items-center justify-between gap-3 text-sm">
      <span className="text-danger">
        Món #{row.id}: {row.error ?? 'không tải được'}
      </span>
      <Button size="sm" variant="ghost" onClick={() => forgetFood(row.id)}>
        Bỏ khỏi danh sách
      </Button>
    </div>
  )
}
