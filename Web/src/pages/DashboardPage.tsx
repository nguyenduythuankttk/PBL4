import { useQuery } from '@tanstack/react-query'
import { ChevronRight, Soup, Store, UtensilsCrossed } from 'lucide-react'
import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { Link, useNavigate } from 'react-router'
import { errorMessage } from '../api/errors'
import { listFoods } from '../api/foods'
import { queryKeys } from '../api/queryKeys'
import { listStores } from '../api/stores'
import { useAuth } from '../auth/AuthContext'
import { useMe } from '../auth/useMe'
import { Button } from '../components/ui/Button'
import { Card, CardHeader } from '../components/ui/Card'
import { Skeleton } from '../components/ui/Feedback'
import { Field, Input } from '../components/ui/Field'
import { env } from '../config/env'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { useHealth } from '../hooks/useHealth'
import { cn } from '../lib/cn'
import { formatTime } from '../lib/format'
import { parsePositiveInt } from '../lib/validators'

const today = new Intl.DateTimeFormat('vi-VN', { weekday: 'long', day: 'numeric', month: 'long' })

function greeting(hour: number) {
  if (hour < 11) return 'Chào buổi sáng'
  if (hour < 14) return 'Chào buổi trưa'
  if (hour < 18) return 'Chào buổi chiều'
  return 'Chào buổi tối'
}

/** Một ô trong dải số liệu: nhãn nhỏ, con số lớn, dòng phụ và liên kết ở chân */
function Metric({ label, children, sub, footer }: { label: string; children: ReactNode; sub?: ReactNode; footer?: ReactNode }) {
  return (
    <div className="flex min-w-0 flex-col bg-surface px-5 py-5 sm:px-6">
      <p className="text-[13px] font-medium text-muted">{label}</p>
      <div className="mt-2.5 font-display text-[1.9rem] leading-none font-extrabold tracking-[-0.015em] text-fg tabular sm:text-[2.15rem]">
        {children}
      </div>
      {sub && <div className="mt-2 text-xs leading-relaxed text-muted">{sub}</div>}
      {footer && <div className="mt-auto pt-4 text-[13px]">{footer}</div>}
    </div>
  )
}

const linkCls = 'font-medium text-primary underline-offset-4 hover:underline'

function ServerMetric() {
  const { data, error, isPending, isFetching, refetch, dataUpdatedAt } = useHealth()
  const up = !!data && data.status === 'ok' && !error
  return (
    <Metric
      label="Máy chủ API"
      sub={
        isPending ? null : up ? (
          <>
            {env.apiOrigin.replace(/^https?:\/\//, '')} phản hồi {data.latencyMs} ms, lúc {formatTime(dataUpdatedAt)}
          </>
        ) : (
          errorMessage(error)
        )
      }
      footer={
        <button type="button" onClick={() => refetch()} disabled={isFetching} className={cn(linkCls, 'disabled:opacity-50')}>
          {isFetching ? 'Đang kiểm tra…' : 'Kiểm tra lại'}
        </button>
      }
    >
      {isPending ? (
        <Skeleton className="h-8 w-28" />
      ) : (
        <span className="flex items-center gap-2.5">
          <span className={cn('size-2.5 rounded-full', up ? 'bg-success' : 'bg-danger')} aria-hidden />
          <span className={up ? undefined : 'text-danger'}>{up ? 'Ổn định' : 'Mất kết nối'}</span>
        </span>
      )}
    </Metric>
  )
}

function useNow(intervalMs: number) {
  const [now, setNow] = useState(() => Date.now())
  useEffect(() => {
    const t = setInterval(() => setNow(Date.now()), intervalMs)
    return () => clearInterval(t)
  }, [intervalMs])
  return now
}

function SessionMetric() {
  const { claims } = useAuth()
  const now = useNow(30_000)
  const exp = claims?.exp ? claims.exp * 1000 : null
  const minutesLeft = exp ? Math.max(0, Math.round((exp - now) / 60_000)) : null
  return (
    <Metric
      label="Phiên đăng nhập"
      sub={exp ? `Token hết hạn lúc ${formatTime(exp)}, sẽ tự gia hạn.` : 'Tự gia hạn khi token hết hạn.'}
    >
      {minutesLeft === null ? '—' : minutesLeft > 0 ? `${minutesLeft} phút` : 'Sắp gia hạn'}
    </Metric>
  )
}

function StoresMetric() {
  // chỉ cần total nên lấy trang 1 với size 1
  const query = { page: 1, size: 1 }
  const { data, error, isPending } = useQuery({
    queryKey: queryKeys.stores(query),
    queryFn: ({ signal }) => listStores(query, signal),
  })
  return (
    <Metric
      label="Quán ăn"
      sub={error ? <span className="text-danger">{errorMessage(error)}</span> : 'Đang có trong hệ thống'}
      footer={
        <Link to="/stores" viewTransition className={linkCls}>
          Xem danh sách quán
        </Link>
      }
    >
      {isPending ? <Skeleton className="h-8 w-16" /> : error ? '—' : `${data.total} quán`}
    </Metric>
  )
}

function FoodsMetric() {
  const query = { page: 1, size: 1 }
  const { data, error, isPending } = useQuery({
    queryKey: queryKeys.foods(query),
    queryFn: ({ signal }) => listFoods(query, signal),
  })
  return (
    <Metric
      label="Món ăn"
      sub={error ? <span className="text-danger">{errorMessage(error)}</span> : 'Đang có trong hệ thống'}
      footer={
        <Link to="/foods" viewTransition className={linkCls}>
          Mở danh sách món
        </Link>
      }
    >
      {isPending ? <Skeleton className="h-8 w-16" /> : error ? '—' : `${data?.total ?? 0} món`}
    </Metric>
  )
}

function QuickOpen({ id, label, placeholder, buttonLabel, to }: { id: string; label: string; placeholder: string; buttonLabel: string; to(id: number): string }) {
  const navigate = useNavigate()
  const [value, setValue] = useState('')
  const [error, setError] = useState<string | null>(null)
  const submit = (e: FormEvent) => {
    e.preventDefault()
    const n = parsePositiveInt(value)
    if (!n) return setError('Nhập ID là số nguyên dương')
    navigate(to(n), { viewTransition: true })
  }
  return (
    <form onSubmit={submit} noValidate>
      <Field id={id} label={label} error={error ?? undefined}>
        <div className="flex gap-2">
          <Input
            inputMode="numeric"
            placeholder={placeholder}
            value={value}
            onChange={(e) => {
              setValue(e.target.value)
              setError(null)
            }}
          />
          <Button type="submit">{buttonLabel}</Button>
        </div>
      </Field>
    </form>
  )
}

const ACTIONS = [
  { to: '/foods/new', icon: Soup, title: 'Thêm món ăn', text: 'Tên, label nhận diện, từ khoá tìm kiếm và ảnh' },
  { to: '/stores/new', icon: Store, title: 'Thêm quán ăn', text: 'Địa chỉ, toạ độ và giờ mở cửa' },
  { to: '/stores', icon: UtensilsCrossed, title: 'Sửa menu của quán', text: 'Giá bán theo size, bật hoặc tắt món đang bán' },
]


export function DashboardPage() {
  useDocumentTitle('Tổng quan')
  const { data: me } = useMe()
  const now = new Date(useNow(60_000))

  return (
    <>
      {/* khay xanh nhạt như trang đăng nhập; dải số liệu đè lên mép dưới của khay */}
      <header className="rounded-panel bg-primary-soft px-6 pt-8 pb-24 sm:px-10 sm:pt-11 sm:pb-28">
        <h1 className="text-[2.5rem] leading-[1.02] font-black tracking-[-0.03em] text-balance text-primary-soft-fg sm:text-[3.25rem] lg:text-[4rem]">
          {me ? (
            <>
              {greeting(now.getHours())},{' '}
              <span className="text-primary">{me.username}</span>
            </>
          ) : (
            'Tổng quan'
          )}
        </h1>
        <p className="mt-4 max-w-2xl text-[15px] leading-relaxed text-pretty text-primary-soft-fg/80 sm:text-base">
          {today.format(now).replace(/^./, (c) => c.toUpperCase())}. Tình trạng hệ thống và những việc hay làm.
        </p>
      </header>

      <Card className="relative mx-2 -mt-16 overflow-hidden shadow-float sm:mx-4 sm:-mt-20">
        <div className="grid gap-px bg-line sm:grid-cols-2 xl:grid-cols-4">
          <ServerMetric />
          <SessionMetric />
          <StoresMetric />
          <FoodsMetric />
        </div>
      </Card>

      <Card className="mt-8">
        <CardHeader title="Việc thường làm" />
        <ul className="px-2 pt-2 sm:px-3">
          {ACTIONS.map(({ to, icon: Icon, title, text }) => (
            <li key={to}>
              <Link
                to={to}
                viewTransition
                className="group flex items-center gap-4 rounded-tile px-3 py-3.5 transition-colors duration-200 hover:bg-subtle/70"
              >
                <span className="grid size-11 shrink-0 place-items-center rounded-full bg-primary-soft text-primary transition-transform duration-200 ease-soft group-hover:scale-105 motion-reduce:transform-none">
                  <Icon className="size-5" aria-hidden />
                </span>
                <span className="min-w-0 flex-1">
                  <span className="block font-display text-base font-bold text-fg">{title}</span>
                  <span className="block text-[13px] leading-relaxed text-muted">{text}</span>
                </span>
                <ChevronRight
                  className="size-4 shrink-0 text-muted transition-transform duration-200 ease-soft group-hover:translate-x-0.5 motion-reduce:transform-none"
                  aria-hidden
                />
              </Link>
            </li>
          ))}
        </ul>
        <div className="mx-5 mt-3 grid gap-5 border-t border-line pt-5 pb-6 sm:mx-6 sm:grid-cols-2">
          <QuickOpen id="quick-store" label="Mở menu của quán" placeholder="ID quán" buttonLabel="Mở menu" to={(id) => `/stores/${id}/menu`} />
          <QuickOpen id="quick-food" label="Tra cứu món theo ID" placeholder="ID món" buttonLabel="Tra cứu" to={(id) => `/foods/${id}`} />
        </div>
      </Card>
    </>
  )
}
