import { useQuery } from '@tanstack/react-query'
import { CameraOff, CircleCheck, RotateCw, ScanEye } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router'
import { errorMessage } from '../../api/errors'
import { queryKeys } from '../../api/queryKeys'
import { getLiveResult, listScans, liveVideoUrl, type LiveResult, type Scan } from '../../api/scans'
import { Button } from '../../components/ui/Button'
import { Card, CardBody, CardHeader } from '../../components/ui/Card'
import { Alert, Badge, EmptyState, ErrorState, LoadingBlock, Spinner, type Tone } from '../../components/ui/Feedback'
import { ImageThumb } from '../../components/ui/ImageThumb'
import { PageHeader } from '../../components/ui/PageHeader'
import { env } from '../../config/env'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { cn } from '../../lib/cn'
import { formatDateTime } from '../../lib/format'

const RECENT = { page: 1, size: 8 }

const STATUS: Record<LiveResult['status'], { label: string; tone: Tone }> = {
  waiting: { label: 'Đang chờ hình từ camera', tone: 'neutral' },
  lost: { label: 'Mất tín hiệu camera', tone: 'danger' },
  none: { label: 'Chưa nhận diện được', tone: 'neutral' },
  confirming: { label: 'Đang xác nhận', tone: 'warning' },
  confirmed: { label: 'Đã chốt món', tone: 'success' },
}

const percent = (v: number) => `${(v * 100).toFixed(1)}%`

/** Thanh độ tin cậy, vạch dọc là ngưỡng (dưới ngưỡng = không nhận diện được) */
function ConfidenceBar({ value, threshold }: { value: number; threshold: number }) {
  const pass = value >= threshold
  return (
    <div className="relative h-2.5 overflow-hidden rounded-full bg-subtle">
      <div
        className={cn('h-full rounded-full transition-[width] duration-300', pass ? 'bg-primary' : 'bg-muted/50')}
        style={{ width: `${Math.min(100, value * 100)}%` }}
      />
      <div className="absolute inset-y-0 w-0.5 bg-fg/60" style={{ left: `${threshold * 100}%` }} aria-hidden />
    </div>
  )
}

function Video({ live }: { live: ReturnType<typeof useLive> }) {
  const [failed, setFailed] = useState(false)
  const status = live.data?.status
  // AI service tắt thì bỏ thẻ img; bật lại thì gắn img mới để trình duyệt mở lại luồng video
  const down = live.isError || failed
  return (
    <Card className="overflow-hidden">
      <div className="relative aspect-[4/3] bg-[rgb(16_24_19)]">
        {down ? (
          <div className="grid size-full place-items-center px-6 text-center text-sm text-white/80">
            <div className="flex flex-col items-center gap-3">
              <CameraOff className="size-8" aria-hidden />
              <p>Không mở được video từ AI service ({env.aiOrigin}).</p>
              {failed && !live.isError && (
                <Button size="sm" icon={<RotateCw />} onClick={() => setFailed(false)}>Thử lại</Button>
              )}
            </div>
          </div>
        ) : (
          <>
            <img src={liveVideoUrl} alt="Video trực tiếp từ camera" className="size-full object-contain" onError={() => setFailed(true)} />
            {/* model chỉ nhìn ô vuông giữa khung (resize 256 rồi cắt 224): 224/256 = 87,5% cạnh ngắn */}
            <div className="pointer-events-none absolute top-1/2 left-1/2 aspect-square h-[87.5%] -translate-1/2 rounded-lg border-2 border-dashed border-white/75" aria-hidden />
            {(status === 'waiting' || status === 'lost') && (
              <p className="absolute inset-x-0 bottom-0 bg-black/55 px-4 py-2 text-center text-sm text-white">{STATUS[status].label}</p>
            )}
          </>
        )}
      </div>
      <p className="px-5 py-3 text-xs text-muted">Đặt món vào trong khung vuông nét đứt, model chỉ nhìn phần này.</p>
    </Card>
  )
}

function LiveStatus({ live }: { live: ReturnType<typeof useLive> }) {
  if (live.isPending) return <Card><LoadingBlock label="Đang kết nối AI service…" /></Card>
  if (live.isError) {
    return (
      <Card>
        <ErrorState
          title="Chưa kết nối được AI service"
          message={`${errorMessage(live.error)} Lệnh: python demo_web.py --source <nguồn camera>`}
          onRetry={() => live.refetch()}
          retrying={live.isFetching}
        />
      </Card>
    )
  }
  const d = live.data
  const { label, tone } = STATUS[d.status]
  const shown = d.status === 'confirmed' ? d.confirmed : d.status === 'confirming' ? d.current : null
  return (
    <Card>
      <CardBody className="space-y-5">
        <div className="flex items-center justify-between gap-3">
          <Badge tone={tone}>{label}</Badge>
          {d.infer_ms != null && <span className="text-xs text-muted tabular">{d.infer_ms} ms/lần đoán</span>}
        </div>
        <div>
          <p className="font-display text-[2rem] leading-tight font-extrabold text-fg">
            {shown ? shown.name : 'Không phải món ăn / chưa rõ'}
          </p>
          {d.current && (
            <div className="mt-3 space-y-1.5">
              <div className="flex justify-between text-xs text-muted">
                <span>Độ tin cậy khung hiện tại</span>
                <span className="tabular">{percent(d.current.confidence)} (ngưỡng {percent(d.threshold)})</span>
              </div>
              <ConfidenceBar value={d.current.confidence} threshold={d.threshold} />
            </div>
          )}
          <div className="mt-3 flex items-center gap-1.5" aria-label={`Xác nhận ${Math.min(d.streak, d.confirm_frames)}/${d.confirm_frames} lần`}>
            {Array.from({ length: d.confirm_frames }, (_, i) => (
              <span key={i} className={cn('size-2.5 rounded-full', i < d.streak ? 'bg-primary' : 'bg-subtle ring-1 ring-edge')} />
            ))}
            <span className="ml-1 text-xs text-muted tabular">{Math.min(d.streak, d.confirm_frames)}/{d.confirm_frames}</span>
          </div>
        </div>
        <div>
          <h3 className="mb-2 text-sm font-semibold text-fg">Top 3 khung hiện tại</h3>
          <ul className="space-y-2">
            {d.top3.map((dish) => (
              <li key={dish.code} className="space-y-1">
                <div className="flex justify-between text-sm"><span>{dish.name}</span><span className="text-muted tabular">{percent(dish.confidence)}</span></div>
                <ConfidenceBar value={dish.confidence} threshold={d.threshold} />
              </li>
            ))}
          </ul>
        </div>
        {d.confirmed && (
          <p className="flex items-center gap-2 rounded-tile bg-success-soft px-3 py-2 text-sm text-success">
            <CircleCheck className="size-4 shrink-0" aria-hidden />
            Chốt {d.confirmed.name} ({percent(d.confirmed.confidence)}) lúc {d.confirmed.time}
          </p>
        )}
      </CardBody>
    </Card>
  )
}

function ScanRow({ scan }: { scan: Scan }) {
  const [top, ...rest] = scan.results
  return (
    <li className="flex gap-4 p-4 sm:px-6">
      <ImageThumb src={scan.image_url} alt="Ảnh lúc chốt món" className="aspect-[4/3] w-28 shrink-0 rounded-tile sm:w-36" />
      <div className="min-w-0 flex-1">
        {top ? (
          <p className="text-base font-bold text-fg">
            <Link to={`/foods/${top.food_id}`} viewTransition className="hover:underline">{top.food_name}</Link>
            <span className="ml-2 text-sm font-medium text-primary tabular">{percent(top.confidence)}</span>
          </p>
        ) : (
          <p className="text-sm font-medium text-warning">Không khớp món nào trong danh mục (kiểm tra label món)</p>
        )}
        {rest.length > 0 && (
          <p className="mt-1 text-xs text-muted">
            Khả năng khác: {rest.slice(0, 2).map((r) => `${r.food_name} ${percent(r.confidence)}`).join(' · ')}
          </p>
        )}
        <div className="mt-2 flex flex-wrap items-center gap-2 text-xs text-muted">
          <Badge tone={scan.source === 'ESP32' ? 'info' : 'neutral'}>{scan.source === 'ESP32' ? 'Camera' : 'Tải lên'}</Badge>
          {scan.device_id != null && <span>Thiết bị #{scan.device_id}</span>}
          <span>{formatDateTime(scan.created_at)}</span>
        </div>
      </div>
    </li>
  )
}

function RecentScans({ live }: { live: ReturnType<typeof useLive> }) {
  const { data, error, isPending, isFetching, refetch } = useQuery({
    queryKey: queryKeys.scans(RECENT),
    queryFn: ({ signal }) => listScans(RECENT, signal),
    refetchInterval: 3000,
  })
  return (
    <Card>
      <CardHeader
        title="Đã lưu vào hệ thống"
        description="Mỗi lần AI chốt món, ảnh và kết quả được lưu vào cơ sở dữ liệu qua backend."
        actions={isFetching && !isPending ? <Spinner className="size-4" /> : null}
      />
      {live.data && live.data.report_to_go === false && (
        <div className="px-5 pt-4 sm:px-6">
          <Alert tone="warning">AI service chưa có device key (biến môi trường PBL4_DEVICE_KEY) nên món đã chốt chưa được gửi sang hệ thống.</Alert>
        </div>
      )}
      {isPending ? <LoadingBlock label="Đang tải kết quả…" /> : error ? (
        <ErrorState message={errorMessage(error)} onRetry={() => refetch()} retrying={isFetching} />
      ) : !data.items.length ? (
        <EmptyState
          icon={ScanEye}
          title="Chưa có món nào được lưu"
          description="Đặt món trước camera. Khi AI chốt món (đủ ngưỡng nhiều lần liên tiếp), kết quả sẽ hiện ở đây."
        />
      ) : (
        <ul className="mt-2 divide-y divide-line">
          {data.items.map((scan) => <ScanRow key={scan.scan_id} scan={scan} />)}
        </ul>
      )}
    </Card>
  )
}

function useLive() {
  return useQuery({
    queryKey: queryKeys.live,
    queryFn: ({ signal }) => getLiveResult(signal),
    // AI service tắt thì hỏi thưa lại, đỡ spam lỗi
    refetchInterval: (query) => (query.state.status === 'error' ? 3000 : 500),
    retry: false,
  })
}

export function LivePage() {
  useDocumentTitle('Camera nhận diện')
  const live = useLive()
  return (
    <>
      <PageHeader
        size="display"
        title="Camera nhận diện"
        description="Video trực tiếp từ camera, AI nhận diện liên tục. Món được chốt khi đủ ngưỡng tin cậy nhiều lần liên tiếp, rồi lưu vào hệ thống."
      />
      <div className="grid gap-6 lg:grid-cols-[minmax(0,1.5fr)_minmax(0,1fr)] lg:items-start">
        {/* key: AI service bật lại thì gắn video mới, xoá trạng thái lỗi cũ */}
        <Video key={live.isError ? 'down' : 'up'} live={live} />
        <LiveStatus live={live} />
      </div>
      <div className="mt-6">
        <RecentScans live={live} />
      </div>
    </>
  )
}
