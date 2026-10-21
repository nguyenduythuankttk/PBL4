import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { MapPin, Pencil, Plus, RotateCw, Search, SearchX, Trash2, UtensilsCrossed } from 'lucide-react'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { toast } from 'sonner'
import { errorMessage, isApiError } from '../../api/errors'
import { deleteMenuItem, listMenu, updateMenuItem } from '../../api/menu'
import { queryKeys } from '../../api/queryKeys'
import { getStore } from '../../api/stores'
import type { MenuItem, MenuSize } from '../../api/types'
import { Button, ButtonLink } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Badge, EmptyState, ErrorState, Skeleton } from '../../components/ui/Feedback'
import { Input, Select, Switch } from '../../components/ui/Field'
import { ConfirmDialog } from '../../components/ui/Modal'
import { PageHeader } from '../../components/ui/PageHeader'
import { Pagination } from '../../components/ui/Pagination'
import { useClientPagination } from '../../hooks/useClientPagination'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { cn } from '../../lib/cn'
import { formatPrice } from '../../lib/format'
import { parsePositiveInt } from '../../lib/validators'
import { MenuCreateDialog, MenuEditDialog } from './MenuItemDialogs'
import { OpenBadge, OpeningHours } from './storeStatus'

const sameRow = (a: MenuItem, b: MenuItem) => a.food_id === b.food_id && a.size === b.size
const rowKey = (m: MenuItem) => `${m.food_id}-${m.size}`

type StatusFilter = 'all' | 'available' | 'unavailable'

export function StoreMenuPage() {
  const id = parsePositiveInt(useParams().storeId)
  if (!id) {
    return (
      <>
        <PageHeader back={{ to: '/stores', label: 'Quán ăn' }} title="Menu quán" />
        <Card>
          <EmptyState icon={SearchX} title="ID quán không hợp lệ" description="ID quán phải là số nguyên dương." />
        </Card>
      </>
    )
  }
  return <StoreMenu key={id} storeId={id} />
}

function StoreMenu({ storeId }: { storeId: number }) {
  const queryClient = useQueryClient()
  const { data: store } = useQuery({
    queryKey: queryKeys.store(storeId),
    queryFn: ({ signal }) => getStore(storeId, signal),
    retry: (count, err) => !isApiError(err, 404) && count < 2,
  })
  const title = store?.name ?? `Quán #${storeId}`
  const back = store ? { to: `/stores/${storeId}`, label: store.name } : { to: '/stores', label: 'Quán ăn' }
  useDocumentTitle(`Menu · ${title}`)

  const [search, setSearch] = useState('')
  const [size, setSize] = useState<MenuSize | 'all'>('all')
  const [status, setStatus] = useState<StatusFilter>('all')
  const [creating, setCreating] = useState(false)
  const [editing, setEditing] = useState<MenuItem | null>(null)
  const [deleting, setDeleting] = useState<MenuItem | null>(null)

  const menuKey = queryKeys.menu(storeId)
  const { data, error, isPending, refetch, isRefetching } = useQuery({
    queryKey: menuKey,
    queryFn: ({ signal }) => listMenu(storeId, signal),
    retry: (count, err) => !isApiError(err, 404) && count < 2,
  })
  const notFound = isApiError(error, 404)

  const toggle = useMutation({
    mutationFn: (item: MenuItem) =>
      updateMenuItem(storeId, item.food_id, item.size, { is_available: !item.is_available }),
    onMutate: async (item) => {
      await queryClient.cancelQueries({ queryKey: menuKey })
      const previous = queryClient.getQueryData<MenuItem[]>(menuKey)
      queryClient.setQueryData<MenuItem[]>(menuKey, (list) =>
        list?.map((m) => (sameRow(m, item) ? { ...m, is_available: !item.is_available } : m)),
      )
      return { previous }
    },
    onError: (err, _item, ctx) => {
      if (ctx?.previous) queryClient.setQueryData(menuKey, ctx.previous)
      toast.error(errorMessage(err))
    },
    onSuccess: (updated) => {
      queryClient.setQueryData<MenuItem[]>(menuKey, (list) => list?.map((m) => (sameRow(m, updated) ? updated : m)))
      queryClient.setQueryData(queryKeys.menuItem(storeId, updated.food_id, updated.size), updated)
      toast.success(
        updated.is_available
          ? `Đã mở bán “${updated.food_name}” (${updated.size})`
          : `Đã ngừng bán “${updated.food_name}” (${updated.size})`,
      )
    },
  })

  const remove = useMutation({
    mutationFn: (item: MenuItem) => deleteMenuItem(storeId, item.food_id, item.size),
    onSuccess: (_, item) => {
      queryClient.setQueryData<MenuItem[]>(menuKey, (list) => list?.filter((m) => !sameRow(m, item)))
      queryClient.removeQueries({ queryKey: queryKeys.menuItem(storeId, item.food_id, item.size) })
      toast.success(`Đã xoá “${item.food_name}” (size ${item.size}) khỏi menu`)
      setDeleting(null)
    },
  })

  const items = data ?? []
  const q = search.trim().toLowerCase()
  const filtered = items.filter(
    (m) =>
      (!q || m.food_name.toLowerCase().includes(q) || String(m.food_id) === q) &&
      (size === 'all' || m.size === size) &&
      (status === 'all' || (status === 'available') === m.is_available),
  )
  const { page, pageCount, pageItems, total, pageSize, setPage } = useClientPagination(filtered, 15)
  const filtering = !!q || size !== 'all' || status !== 'all'

  const stats = {
    rows: items.length,
    foods: new Set(items.map((m) => m.food_id)).size,
    available: items.filter((m) => m.is_available).length,
  }

  const header = (
    <PageHeader
      back={back}
      title={`Menu · ${title}`}
      meta={
        <>
          <Badge className="tabular">Quán #{storeId}</Badge>
          {store && (
            <>
              <OpenBadge store={store} />
              <span className="inline-flex items-center gap-1 text-sm text-muted">
                <MapPin className="size-3.5" aria-hidden />
                {store.address}
              </span>
              <span className="text-sm text-muted">
                <OpeningHours store={store} />
              </span>
            </>
          )}
        </>
      }
      actions={
        data && (
          <Button variant="primary" icon={<Plus />} onClick={() => setCreating(true)}>
            Thêm món vào menu
          </Button>
        )
      }
    />
  )

  if (isPending) {
    return (
      <>
        {header}
        <div className="mb-6 grid grid-cols-3 gap-3 sm:gap-4">
          {[0, 1, 2].map((i) => (
            <Skeleton key={i} className="h-20 rounded-card" />
          ))}
        </div>
        <Skeleton className="h-80 rounded-card" />
      </>
    )
  }

  if (error) {
    return (
      <>
        {header}
        <Card>
          {notFound ? (
            <EmptyState
              icon={SearchX}
              title={`Không tìm thấy quán #${storeId}`}
              description="Quán không tồn tại hoặc ID không đúng."
              action={<ButtonLink to="/stores">Về trang quán ăn</ButtonLink>}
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
      {header}

      <dl className="mb-6 grid grid-cols-3 gap-3 sm:gap-4">
        <Stat label="Món trong menu" value={stats.foods} />
        <Stat label="Đang bán" value={stats.available} hint={`/ ${stats.rows} dòng`} tone="success" />
        <Stat label="Ngừng bán" value={stats.rows - stats.available} tone={stats.rows - stats.available ? 'warning' : undefined} />
      </dl>

      <Card>
        <div className="flex flex-col gap-3 p-4 sm:px-6 sm:py-5 lg:flex-row lg:items-center">
          <div className="flex gap-2 lg:contents">
            <div className="relative flex-1 lg:max-w-sm">
              <Search
                className="pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted"
                aria-hidden
              />
              <Input
                type="search"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Tìm theo tên món hoặc ID món…"
                aria-label="Tìm món trong menu"
                className="pl-10"
              />
            </div>
            <Button
              size="icon"
              onClick={() => refetch()}
              className="lg:order-last lg:ml-auto"
              aria-label="Tải lại menu"
              title="Tải lại"
              disabled={isRefetching}
            >
              <RotateCw className={cn(isRefetching && 'animate-spin')} />
            </Button>
          </div>
          <div className="grid grid-cols-2 gap-2 sm:flex">
            <Select
              value={size}
              onChange={(e) => setSize(e.target.value as MenuSize | 'all')}
              aria-label="Lọc theo size"
              className="sm:w-36"
            >
              <option value="all">Tất cả size</option>
              {[...new Set(items.map((item) => item.size))].sort().map((s) => (
                <option key={s} value={s}>
                  Size {s}
                </option>
              ))}
            </Select>
            <Select
              value={status}
              onChange={(e) => setStatus(e.target.value as StatusFilter)}
              aria-label="Lọc theo trạng thái"
              className="sm:w-40"
            >
              <option value="all">Mọi trạng thái</option>
              <option value="available">Đang bán</option>
              <option value="unavailable">Ngừng bán</option>
            </Select>
          </div>
        </div>

        {items.length === 0 ? (
          <EmptyState
            icon={UtensilsCrossed}
            title="Menu đang trống"
            description="Thêm món (theo size và giá) để người dùng thấy được quán bán gì."
            action={
              <Button variant="primary" icon={<Plus />} onClick={() => setCreating(true)}>
                Thêm món vào menu
              </Button>
            }
          />
        ) : filtered.length === 0 ? (
          <EmptyState
            icon={Search}
            title="Không có món phù hợp bộ lọc"
            action={
              filtering && (
                <Button
                  onClick={() => {
                    setSearch('')
                    setSize('all')
                    setStatus('all')
                  }}
                >
                  Xoá bộ lọc
                </Button>
              )
            }
          />
        ) : (
          <>
            <div className="hidden overflow-x-auto md:block">
              <table className="w-full text-left text-sm [&_td:first-child]:pl-6 [&_td:last-child]:pr-6 [&_th:first-child]:pl-6 [&_th:last-child]:pr-6">
                <thead className="border-b border-line text-[13px] whitespace-nowrap text-muted">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Món</th>
                    <th scope="col" className="px-4 py-3 font-medium">Size</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Giá bán</th>
                    <th scope="col" className="px-4 py-3 font-medium">Trạng thái</th>
                    <th scope="col" className="px-4 py-3"><span className="sr-only">Thao tác</span></th>
                  </tr>
                </thead>
                <tbody className="stagger divide-y divide-line">
                  {pageItems.map((m) => (
                    <tr key={rowKey(m)} className="transition-colors duration-200 hover:bg-subtle/45">
                      <td className="px-4 py-3">
                        <Link to={`/foods/${m.food_id}`} viewTransition className="font-medium text-fg hover:underline">
                          {m.food_name}
                        </Link>
                        <span className="ml-2 text-xs text-muted tabular">#{m.food_id}</span>
                      </td>
                      <td className="px-4 py-3">
                        <SizeBadge size={m.size} />
                      </td>
                      <td className="px-4 py-3 text-right font-medium text-fg tabular">{formatPrice(m.price)}</td>
                      <td className="px-4 py-3">
                        <AvailabilityToggle item={m} onToggle={() => toggle.mutate(m)} busy={toggle.isPending && !!toggle.variables && sameRow(toggle.variables, m)} />
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex justify-end gap-1">
                          <Button variant="ghost" size="icon-sm" onClick={() => setEditing(m)} aria-label={`Sửa ${m.food_name} size ${m.size}`} title="Sửa giá">
                            <Pencil />
                          </Button>
                          <Button variant="danger-ghost" size="icon-sm" onClick={() => setDeleting(m)} aria-label={`Xoá ${m.food_name} size ${m.size}`} title="Xoá khỏi menu">
                            <Trash2 />
                          </Button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <ul className="stagger divide-y divide-line md:hidden">
              {pageItems.map((m) => (
                <li key={rowKey(m)} className="p-4">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <Link to={`/foods/${m.food_id}`} viewTransition className="block truncate font-medium text-fg">
                        {m.food_name}
                      </Link>
                      <div className="mt-1 flex items-center gap-2">
                        <SizeBadge size={m.size} />
                        <span className="text-xs text-muted tabular">#{m.food_id}</span>
                      </div>
                    </div>
                    <p className="font-display text-lg font-bold text-fg tabular">{formatPrice(m.price)}</p>
                  </div>
                  <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
                    <AvailabilityToggle item={m} onToggle={() => toggle.mutate(m)} busy={toggle.isPending && !!toggle.variables && sameRow(toggle.variables, m)} />
                    <div className="flex gap-1">
                      <Button size="sm" onClick={() => setEditing(m)} icon={<Pencil />}>
                        Sửa
                      </Button>
                      <Button size="sm" variant="danger-ghost" onClick={() => setDeleting(m)} icon={<Trash2 />}>
                        Xoá
                      </Button>
                    </div>
                  </div>
                </li>
              ))}
            </ul>

            <div className="border-t border-line px-5 py-4 sm:px-6">
              <Pagination page={page} pageCount={pageCount} total={total} pageSize={pageSize} onPageChange={setPage} />
            </div>
          </>
        )}
      </Card>

      <MenuCreateDialog storeId={storeId} open={creating} existing={items} onClose={() => setCreating(false)} />
      <MenuEditDialog storeId={storeId} item={editing} onClose={() => setEditing(null)} />
      <ConfirmDialog
        open={!!deleting}
        title="Xoá món khỏi menu?"
        confirmLabel="Xoá khỏi menu"
        loading={remove.isPending}
        error={remove.error ? errorMessage(remove.error) : null}
        onConfirm={() => deleting && remove.mutate(deleting)}
        onClose={() => {
          setDeleting(null)
          remove.reset()
        }}
      >
        {deleting && (
          <p>
            <strong className="text-fg">“{deleting.food_name}”</strong> size {deleting.size} (
            {formatPrice(deleting.price)}) sẽ bị xoá khỏi menu của quán. Món ăn vẫn còn trong hệ thống. Nếu chỉ tạm hết
            hàng, hãy tắt “Đang bán” thay vì xoá.
          </p>
        )}
      </ConfirmDialog>
    </>
  )
}

function Stat({ label, value, hint, tone }: { label: string; value: number; hint?: string; tone?: 'success' | 'warning' }) {
  return (
    <div className="rounded-card bg-surface px-5 py-4 shadow-card ring-1 ring-edge">
      <dt className="text-xs leading-tight font-medium text-muted">{label}</dt>
      <dd className="mt-1 flex items-baseline gap-1.5">
        <span
          className={cn(
            'font-display text-[1.65rem] leading-tight font-extrabold tabular',
            tone === 'success' && 'text-success',
            tone === 'warning' && 'text-warning',
            !tone && 'text-fg',
          )}
        >
          {value}
        </span>
        {hint && <span className="hidden text-xs text-muted sm:inline">{hint}</span>}
      </dd>
    </div>
  )
}

function SizeBadge({ size }: { size: MenuSize }) {
  return (
    <span className="inline-grid size-7 place-items-center rounded-full bg-subtle text-xs font-semibold text-fg">
      {size}
    </span>
  )
}

function AvailabilityToggle({ item, onToggle, busy }: { item: MenuItem; onToggle(): void; busy: boolean }) {
  return (
    <div className="flex items-center gap-2.5">
      <Switch
        checked={item.is_available}
        onCheckedChange={onToggle}
        disabled={busy}
        label={`${item.food_name} size ${item.size}: ${item.is_available ? 'đang bán' : 'ngừng bán'}`}
      />
      <span className={cn('text-sm', item.is_available ? 'text-success' : 'text-muted')}>
        {item.is_available ? 'Đang bán' : 'Ngừng bán'}
      </span>
    </div>
  )
}
