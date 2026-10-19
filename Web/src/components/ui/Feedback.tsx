import { AlertTriangle, CheckCircle2, Info, Loader2, OctagonAlert, RotateCw, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { Button } from './Button'

export function Spinner({ className, label = 'Đang tải' }: { className?: string; label?: string }) {
  return <Loader2 className={cn('size-5 animate-spin text-muted', className)} aria-label={label} role="status" />
}

export function Skeleton({ className }: { className?: string }) {
  return <div className={cn('animate-pulse rounded-full bg-subtle', className)} aria-hidden />
}

/** Khối tải toàn vùng, dùng khi chưa có dữ liệu lần đầu */
export function LoadingBlock({ label = 'Đang tải dữ liệu…', className }: { label?: string; className?: string }) {
  return (
    <div className={cn('flex flex-col items-center justify-center gap-3 py-16 text-sm text-muted', className)}>
      <Spinner className="size-6" label={label} />
      <span>{label}</span>
    </div>
  )
}

export type Tone = 'neutral' | 'primary' | 'success' | 'danger' | 'warning' | 'info'

const badgeTones: Record<Tone, string> = {
  neutral: 'bg-subtle text-muted',
  primary: 'bg-primary-soft text-primary-soft-fg',
  success: 'bg-success-soft text-success',
  danger: 'bg-danger-soft text-danger',
  warning: 'bg-warning-soft text-warning',
  info: 'bg-info-soft text-info',
}

export function Badge({ tone = 'neutral', className, children }: { tone?: Tone; className?: string; children: ReactNode }) {
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs leading-5 font-medium whitespace-nowrap',
        badgeTones[tone],
        className,
      )}
    >
      {children}
    </span>
  )
}

/** Biểu tượng đặt trên "chiếc đĩa": hai vòng tròn đồng tâm nhạt, hợp với chủ đề món ăn */
function Plate({ className, children }: { className?: string; children: ReactNode }) {
  return (
    <div className={cn('grid size-20 place-items-center rounded-full bg-subtle/70 ring-1 ring-edge', className)}>
      <div className="grid size-13 place-items-center rounded-full bg-surface shadow-raised">{children}</div>
    </div>
  )
}

interface EmptyStateProps {
  icon: LucideIcon
  title: string
  description?: ReactNode
  action?: ReactNode
  className?: string
}

export function EmptyState({ icon: Icon, title, description, action, className }: EmptyStateProps) {
  return (
    <div className={cn('flex flex-col items-center px-6 py-14 text-center', className)}>
      <Plate className="mb-5 text-muted">
        <Icon className="size-6" aria-hidden />
      </Plate>
      <h3 className="text-lg font-bold text-fg">{title}</h3>
      {description && <p className="mt-2 max-w-md text-sm leading-relaxed text-muted">{description}</p>}
      {action && <div className="mt-5 flex flex-wrap justify-center gap-2">{action}</div>}
    </div>
  )
}

interface ErrorStateProps {
  title?: string
  message: string
  onRetry?: () => void
  retrying?: boolean
  action?: ReactNode
  className?: string
}

export function ErrorState({
  title = 'Không tải được dữ liệu',
  message,
  onRetry,
  retrying,
  action,
  className,
}: ErrorStateProps) {
  return (
    <div className={cn('flex flex-col items-center px-6 py-14 text-center', className)} role="alert">
      <Plate className="mb-5 text-danger">
        <OctagonAlert className="size-6" aria-hidden />
      </Plate>
      <h3 className="text-lg font-bold text-fg">{title}</h3>
      <p className="mt-2 max-w-md text-sm leading-relaxed text-muted">{message}</p>
      {(onRetry || action) && (
        <div className="mt-5 flex flex-wrap justify-center gap-2">
          {onRetry && (
            <Button onClick={onRetry} loading={retrying} icon={<RotateCw />}>
              Thử lại
            </Button>
          )}
          {action}
        </div>
      )}
    </div>
  )
}

const alertTones = {
  info: { cls: 'bg-info-soft text-info', Icon: Info },
  warning: { cls: 'bg-warning-soft text-warning', Icon: AlertTriangle },
  danger: { cls: 'bg-danger-soft text-danger', Icon: OctagonAlert },
  success: { cls: 'bg-success-soft text-success', Icon: CheckCircle2 },
} as const

interface AlertProps {
  tone?: keyof typeof alertTones
  title?: ReactNode
  children?: ReactNode
  action?: ReactNode
  className?: string
}

export function Alert({ tone = 'info', title, children, action, className }: AlertProps) {
  const { cls, Icon } = alertTones[tone]
  return (
    <div
      className={cn('flex gap-3 rounded-tile px-4 py-3.5 text-sm leading-relaxed', cls, className)}
      role={tone === 'danger' ? 'alert' : 'status'}
    >
      <Icon className="mt-0.5 size-4 shrink-0" aria-hidden />
      <div className="min-w-0 flex-1">
        {title && <p className="font-semibold">{title}</p>}
        {children && <div className={cn('text-fg/80', title && 'mt-0.5')}>{children}</div>}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  )
}
