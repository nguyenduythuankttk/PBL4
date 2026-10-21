import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Cpu, Pencil, Plus, QrCode, Search } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router'
import { listDevices, type Device } from '../../api/devices'
import { errorMessage } from '../../api/errors'
import { queryKeys } from '../../api/queryKeys'
import { useAuth } from '../../auth/AuthContext'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { EmptyState, ErrorState, LoadingBlock, Spinner } from '../../components/ui/Feedback'
import { Input } from '../../components/ui/Field'
import { PageHeader } from '../../components/ui/PageHeader'
import { Pagination } from '../../components/ui/Pagination'
import { useDebouncedValue } from '../../hooks/useDebouncedValue'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { formatDateTime } from '../../lib/format'
import { parsePositiveInt } from '../../lib/validators'
import { DeviceDialog } from './DeviceDialog'
import { DeviceLocationLink } from './DeviceLocationLink'
import { DeviceShareDialog } from './DeviceShareDialog'

const PAGE_SIZE = 10

export function DevicesPage() {
  useDocumentTitle('Thiết bị ESP')
  const [params, setParams] = useSearchParams()
  const search = params.get('q') ?? ''
  const page = parsePositiveInt(params.get('page')) ?? 1
  const q = useDebouncedValue(search.trim(), 350)
  const [editing, setEditing] = useState<Device | 'new' | null>(null)
  const [sharing, setSharing] = useState<Device | null>(null)
  // server chỉ cho chủ thiết bị tạo QR chia sẻ (thiết bị do chính admin này đăng ký)
  const userId = useAuth().claims?.sub
  const query = { q: q || undefined, page, size: PAGE_SIZE }
  const { data, error, isPending, isFetching, isPlaceholderData, refetch } = useQuery({
    queryKey: queryKeys.devices(query),
    queryFn: ({ signal }) => listDevices(query, signal),
    placeholderData: keepPreviousData,
  })
  const total = data?.total ?? 0
  const pageCount = Math.max(1, Math.ceil(total / PAGE_SIZE))

  useEffect(() => {
    if (!data || isPlaceholderData || q !== search.trim() || page <= pageCount) return
    setParams((previous) => {
      const next = new URLSearchParams(previous)
      if (pageCount > 1) next.set('page', String(pageCount))
      else next.delete('page')
      return next
    }, { replace: true })
  }, [data, isPlaceholderData, q, search, page, pageCount, setParams])

  const setSearch = (value: string) => setParams((previous) => {
    const next = new URLSearchParams(previous)
    if (value) next.set('q', value)
    else next.delete('q')
    next.delete('page')
    return next
  }, { replace: true })

  return (
    <>
      <PageHeader
        size="display"
        title="Thiết bị ESP"
        count={data ? total : undefined}
        description="Đăng ký ESP, tìm thiết bị và quản lý vị trí lắp đặt trên bản đồ."
        actions={<Button variant="primary" onClick={() => setEditing('new')} icon={<Plus aria-hidden />}>Thêm thiết bị</Button>}
      />
      <Card>
        <div className="flex flex-col gap-3 border-b border-line p-4 sm:flex-row sm:items-center sm:justify-between sm:px-6 sm:py-5">
          <div className="relative w-full sm:max-w-sm">
            <Search className="pointer-events-none absolute top-1/2 left-3.5 size-4 -translate-y-1/2 text-muted" aria-hidden />
            <Input type="search" value={search} maxLength={100} onChange={(event) => setSearch(event.target.value)} placeholder="Tìm theo tên hoặc mã thiết bị…" aria-label="Tìm thiết bị" className="pl-10" />
          </div>
          <p className="flex items-center gap-2 text-sm text-muted" aria-live="polite" aria-atomic="true">
            {isFetching && !isPending && <Spinner className="size-4" />}
            {data && `${total} thiết bị`}
          </p>
        </div>
        {isPending ? <LoadingBlock label="Đang tải thiết bị…" /> : error ? (
          <ErrorState message={errorMessage(error)} onRetry={() => refetch()} retrying={isFetching} />
        ) : !data?.items.length ? (
          <EmptyState
            icon={q ? Search : Cpu}
            title={q ? 'Không tìm thấy thiết bị' : 'Chưa có thiết bị ESP'}
            description={q ? `Không có thiết bị phù hợp với “${q}”. Thử tên khác hoặc mã dạng #12.` : 'Thêm thiết bị đầu tiên và khai báo tọa độ để dễ dàng xác định vị trí.'}
            action={q ? <Button onClick={() => setSearch('')}>Xoá từ khoá</Button> : <Button variant="primary" onClick={() => setEditing('new')}>Thêm thiết bị</Button>}
          />
        ) : (
          <>
            <ul className={`divide-y divide-line ${isPlaceholderData ? 'opacity-60' : ''}`} aria-busy={isFetching}>
              {data.items.map((device) => (
                <li key={device.device_id} className="flex flex-col gap-4 p-4 sm:px-6 lg:flex-row lg:items-center lg:justify-between">
                  <div className="flex min-w-0 gap-3">
                    <div className="grid size-11 shrink-0 place-items-center rounded-2xl bg-primary-soft text-primary"><Cpu className="size-5" aria-hidden /></div>
                    <div className="min-w-0">
                      <div className="flex flex-wrap items-baseline gap-x-2">
                        <h2 className="break-words font-display text-base font-bold text-fg [overflow-wrap:anywhere]">{device.name}</h2>
                        <span className="text-xs text-muted">#{device.device_id}</span>
                      </div>
                      {device.latitude != null && device.longitude != null ? (
                        <p className="mt-1 text-sm text-muted tabular">Vĩ độ {device.latitude} · Kinh độ {device.longitude}</p>
                      ) : <p className="mt-1 text-sm text-muted">Chưa có tọa độ · Cập nhật vị trí cho thiết bị này.</p>}
                      <p className="mt-1 text-xs text-muted">
                        {device.last_seen_at ? `Hoạt động gần nhất: ${formatDateTime(device.last_seen_at)}` : 'Chưa ghi nhận hoạt động'}
                      </p>
                    </div>
                  </div>
                  <div className="flex shrink-0 flex-wrap gap-2">
                    <DeviceLocationLink latitude={device.latitude} longitude={device.longitude} name={device.name} />
                    {device.owner_id === userId && (
                      <Button size="sm" onClick={() => setSharing(device)} icon={<QrCode aria-hidden />} aria-label={`Chia sẻ ${device.name}`}>Chia sẻ</Button>
                    )}
                    <Button size="sm" onClick={() => setEditing(device)} icon={<Pencil aria-hidden />} aria-label={`Cập nhật ${device.name}`}>Cập nhật</Button>
                  </div>
                </li>
              ))}
            </ul>
            <div className="border-t border-line px-4 py-4 sm:px-6">
              <Pagination page={Math.min(page, pageCount)} pageCount={pageCount} total={total} pageSize={PAGE_SIZE} onPageChange={(value) => setParams((previous) => {
                const next = new URLSearchParams(previous)
                if (value > 1) next.set('page', String(value))
                else next.delete('page')
                return next
              })} />
            </div>
          </>
        )}
      </Card>
      {sharing && <DeviceShareDialog key={sharing.device_id} device={sharing} onClose={() => setSharing(null)} />}
      {editing && <DeviceDialog key={editing === 'new' ? 'new' : editing.device_id} device={editing === 'new' ? undefined : editing} onClose={() => setEditing(null)} />}
    </>
  )
}
