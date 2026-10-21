import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Heart, History, Pencil, Search, Trash2 } from 'lucide-react'
import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { toast } from 'sonner'
import { errorMessage } from '../api/errors'
import { deleteFavorite, listFavorites } from '../api/favorites'
import { getFood } from '../api/foods'
import { clearHistory, deleteHistory, getHistory, listHistory, updateHistory } from '../api/history'
import { queryKeys } from '../api/queryKeys'
import { getStore } from '../api/stores'
import type { SearchHistory, TargetKind } from '../api/types'
import { Button, ButtonLink } from './ui/Button'
import { Card, CardBody, CardHeader } from './ui/Card'
import { Alert, EmptyState, ErrorState, LoadingBlock } from './ui/Feedback'
import { Field, Input } from './ui/Field'
import { ConfirmDialog, Modal } from './ui/Modal'
import { Pagination } from './ui/Pagination'

const PAGE_SIZE = 5

export function ProfileActivity() {
  return <div className="mt-6 space-y-6"><FavoritesCard /><HistoryCard /></div>
}

function FavoriteName({ kind, id }: { kind: TargetKind; id: number }) {
  const target = useQuery({
    queryKey: kind === 'foods' ? queryKeys.food(id) : queryKeys.store(id),
    queryFn: async ({ signal }) => kind === 'foods' ? await getFood(id, signal) : await getStore(id, signal),
    retry: false,
  })
  return <Link to={`/${kind}/${id}`} className="min-w-0 flex-1 break-words font-medium text-fg hover:underline">
    {target.data?.name ?? `${kind === 'foods' ? 'Món' : 'Quán'} #${id}`}
  </Link>
}

function FavoritesCard() {
  const queryClient = useQueryClient()
  const [kind, setKind] = useState<TargetKind>('foods')
  const [page, setPage] = useState(1)
  const query = { page, size: PAGE_SIZE }
  const favorites = useQuery({ queryKey: queryKeys.favoriteList(kind, query), queryFn: ({ signal }) => listFavorites(kind, query, signal) })
  const total = favorites.data?.total ?? 0
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE))
  useEffect(() => { if (favorites.data && page > pageCount) setPage(pageCount) }, [favorites.data, page, pageCount])
  const remove = useMutation({
    mutationFn: ({ targetKind, id }: { targetKind: TargetKind; id: number }) => deleteFavorite(targetKind, id),
    onSuccess: async (_, { targetKind, id }) => {
      queryClient.setQueryData(queryKeys.favorite(targetKind, id), null)
      await queryClient.invalidateQueries({ queryKey: queryKeys.favorites })
      toast.success('Đã bỏ yêu thích')
    },
  })
  return <Card>
    <CardHeader title="Yêu thích của tôi" description="Món và quán bạn đã lưu trên tài khoản." />
    <CardBody className="space-y-4">
      <div className="flex gap-2" role="group" aria-label="Loại yêu thích">
        {(['foods', 'stores'] as const).map((value) => <Button key={value} aria-pressed={kind === value} variant={kind === value ? 'primary' : 'secondary'}
          onClick={() => { setKind(value); setPage(1); remove.reset() }}>{value === 'foods' ? 'Món ăn' : 'Quán ăn'}</Button>)}
      </div>
      {remove.error && <Alert tone="danger">{errorMessage(remove.error)}</Alert>}
      {favorites.isPending ? <LoadingBlock label="Đang tải yêu thích…" /> : favorites.error ? <ErrorState message={errorMessage(favorites.error)} onRetry={() => favorites.refetch()} retrying={favorites.isRefetching} /> : !favorites.data?.items.length ? (
        <EmptyState icon={Heart} title="Chưa có mục yêu thích" description="Mở trang chi tiết món hoặc quán và chọn Yêu thích." action={<ButtonLink to={`/${kind}`}>Khám phá {kind === 'foods' ? 'món ăn' : 'quán ăn'}</ButtonLink>} />
      ) : <>
        <ul className="divide-y divide-line">{favorites.data.items.map((item) => {
          const id = (kind === 'foods' ? item.food_id : item.store_id)!
          return <li key={id} className="flex flex-wrap items-center gap-3 py-3"><FavoriteName kind={kind} id={id} /><Button size="sm" variant="danger-ghost" disabled={remove.isPending} onClick={() => remove.mutate({ targetKind: kind, id })}>Bỏ yêu thích</Button></li>
        })}</ul>
        <Pagination page={Math.min(page, pageCount)} pageCount={pageCount} pageSize={PAGE_SIZE} total={total} onPageChange={setPage} />
      </>}
    </CardBody>
  </Card>
}

function HistoryCard() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(1)
  const [q, setQ] = useState('')
  const [search, setSearch] = useState('')
  const [editing, setEditing] = useState<number | null>(null)
  const [deleting, setDeleting] = useState<SearchHistory | 'all' | null>(null)
  const query = { page, size: PAGE_SIZE, q }
  const history = useQuery({ queryKey: queryKeys.historyList(query), queryFn: ({ signal }) => listHistory(query, signal) })
  const total = history.data?.total ?? 0
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE))
  useEffect(() => { if (history.data && page > pageCount) setPage(pageCount) }, [history.data, page, pageCount])
  const remove = useMutation({
    mutationFn: (target: SearchHistory | 'all') => target === 'all' ? clearHistory() : deleteHistory(target.history_id),
    onSuccess: async () => { setDeleting(null); await queryClient.invalidateQueries({ queryKey: queryKeys.history }); toast.success('Đã xoá lịch sử') },
  })
  return <Card>
    <CardHeader title="Lịch sử tìm kiếm" description="Từ khoá được lưu khi bạn bấm Tìm kiếm ở danh sách món hoặc quán."
      actions={<Button variant="danger-ghost" icon={<Trash2 />} disabled={!total} onClick={() => setDeleting('all')}>Xoá toàn bộ</Button>} />
    <CardBody className="space-y-4">
      <form onSubmit={(event) => { event.preventDefault(); setQ(search.trim()); setPage(1) }} className="flex flex-col gap-2 sm:flex-row">
        <Input type="search" maxLength={255} aria-label="Lọc lịch sử tìm kiếm" placeholder="Lọc theo từ khoá…" value={search} onChange={(event) => setSearch(event.target.value)} />
        <Button type="submit" icon={<Search />}>Lọc lịch sử</Button>
      </form>
      {history.isPending ? <LoadingBlock label="Đang tải lịch sử…" /> : history.error ? <ErrorState message={errorMessage(history.error)} onRetry={() => history.refetch()} retrying={history.isRefetching} /> : !history.data?.items.length ? (
        <EmptyState icon={History} title={q ? 'Không có lịch sử phù hợp' : 'Chưa có lịch sử tìm kiếm'} description="Tìm món hoặc quán để lưu từ khoá vào lịch sử của bạn." />
      ) : <>
        <ul className="divide-y divide-line">{history.data.items.map((item) => <li key={item.history_id} className="flex flex-wrap items-center gap-3 py-3">
          <div className="min-w-0 flex-1"><p className="break-words font-medium text-fg">{item.keyword}</p><time dateTime={item.created_at} className="text-xs text-muted">{new Date(item.created_at).toLocaleString('vi-VN')}</time></div>
          <div className="flex flex-wrap gap-2">
            <ButtonLink size="sm" to={`/foods?q=${encodeURIComponent(item.keyword)}`}>Tìm món</ButtonLink>
            <ButtonLink size="sm" to={`/stores?q=${encodeURIComponent(item.keyword)}`}>Tìm quán</ButtonLink>
            <Button size="icon-sm" aria-label={`Sửa từ khoá ${item.keyword}`} onClick={() => setEditing(item.history_id)}><Pencil /></Button>
            <Button size="icon-sm" variant="danger-ghost" aria-label={`Xoá từ khoá ${item.keyword}`} onClick={() => setDeleting(item)}><Trash2 /></Button>
          </div>
        </li>)}</ul>
        <Pagination page={Math.min(page, pageCount)} pageCount={pageCount} pageSize={PAGE_SIZE} total={total} onPageChange={setPage} />
      </>}
    </CardBody>
    <Modal open={editing !== null} onClose={() => setEditing(null)} title="Sửa từ khoá đã lưu" size="sm">
      {editing !== null && <HistoryEditor id={editing} onCancel={() => setEditing(null)} onSaved={async () => { setEditing(null); await queryClient.invalidateQueries({ queryKey: queryKeys.history }) }} />}
    </Modal>
    <ConfirmDialog open={deleting !== null} title={deleting === 'all' ? 'Xoá toàn bộ lịch sử?' : 'Xoá từ khoá này?'} confirmLabel="Xoá lịch sử" loading={remove.isPending}
      error={remove.error ? errorMessage(remove.error) : null} onConfirm={() => deleting && remove.mutate(deleting)} onClose={() => { setDeleting(null); remove.reset() }}>
      {deleting === 'all' ? 'Toàn bộ lịch sử tìm kiếm của bạn sẽ bị xoá, bao gồm các từ khoá ngoài bộ lọc hiện tại.' : 'Từ khoá này sẽ bị xoá khỏi lịch sử của bạn.'}
    </ConfirmDialog>
  </Card>
}

function HistoryEditor({ id, onCancel, onSaved }: { id: number; onCancel(): void; onSaved(): Promise<void> }) {
  const history = useQuery({ queryKey: queryKeys.historyItem(id), queryFn: ({ signal }) => getHistory(id, signal) })
  if (history.isPending) return <LoadingBlock label="Đang tải từ khoá…" />
  if (history.error) return <ErrorState message={errorMessage(history.error)} onRetry={() => history.refetch()} retrying={history.isRefetching} />
  return <HistoryForm item={history.data} onCancel={onCancel} onSaved={onSaved} />
}

function HistoryForm({ item, onCancel, onSaved }: { item: SearchHistory; onCancel(): void; onSaved(): Promise<void> }) {
  const [keyword, setKeyword] = useState(item.keyword)
  const save = useMutation({ mutationFn: () => updateHistory(item.history_id, keyword.trim()), onSuccess: async () => { await onSaved(); toast.success('Đã sửa từ khoá') } })
  const submit = (event: FormEvent) => { event.preventDefault(); if (keyword.trim()) save.mutate() }
  return <form onSubmit={submit} className="space-y-4 pb-3">
    {save.error && <Alert tone="danger">{errorMessage(save.error)}</Alert>}
    <Field id="history-keyword" label="Từ khoá" required><Input value={keyword} maxLength={255} required autoFocus onChange={(event) => setKeyword(event.target.value)} /></Field>
    <div className="flex justify-end gap-2"><Button onClick={onCancel} disabled={save.isPending}>Huỷ</Button><Button type="submit" variant="primary" disabled={!keyword.trim()} loading={save.isPending}>Lưu từ khoá</Button></div>
  </form>
}
