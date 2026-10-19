import { X } from 'lucide-react'
import { useEffect, useId, useRef, type ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { Button } from './Button'
import { Alert } from './Feedback'

interface ModalProps {
  open: boolean
  onClose(): void
  title: ReactNode
  description?: ReactNode
  children?: ReactNode
  footer?: ReactNode
  /** false khi đang gửi dữ liệu: không cho đóng bằng Esc / bấm ra ngoài */
  dismissible?: boolean
  size?: 'sm' | 'md' | 'lg'
}

const widths = { sm: 'max-w-md', md: 'max-w-lg', lg: 'max-w-2xl' }

/**
 * Hộp thoại dựa trên <dialog> gốc của trình duyệt: tự khoá focus bên trong, Esc để đóng.
 * Lỗi trong hộp thoại nên hiển thị ngay bên trong (toast nằm dưới lớp phủ của dialog).
 */
export function Modal({ open, onClose, title, description, children, footer, dismissible = true, size = 'md' }: ModalProps) {
  const ref = useRef<HTMLDialogElement>(null)
  const titleId = useId()
  const descId = useId()

  useEffect(() => {
    const dialog = ref.current
    if (!dialog) return
    if (open && !dialog.open) {
      if (typeof dialog.showModal === 'function') dialog.showModal()
      else dialog.setAttribute('open', '')
    } else if (!open && dialog.open) {
      if (typeof dialog.close === 'function') dialog.close()
      else dialog.removeAttribute('open')
    }
  }, [open])

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      aria-describedby={description ? descId : undefined}
      onCancel={(e) => {
        e.preventDefault() // trạng thái đóng/mở do React quản lý
        if (dismissible) onClose()
      }}
      onClick={(e) => {
        if (e.target === e.currentTarget && dismissible) onClose()
      }}
      className={cn(
        'm-auto w-[calc(100%-2rem)] overflow-visible rounded-panel bg-surface p-0 text-fg shadow-float ring-1 ring-edge backdrop:bg-[rgb(16_24_19/0.32)] backdrop:backdrop-blur-[2px]',
        widths[size],
      )}
    >
      {open && (
        <div className="flex max-h-[calc(100dvh-2rem)] flex-col">
          <div className="flex items-start justify-between gap-4 px-6 pt-6 pb-4">
            <div className="min-w-0">
              <h2 id={titleId} className="text-xl leading-snug font-bold text-fg">
                {title}
              </h2>
              {description && (
                <p id={descId} className="mt-1.5 text-sm leading-relaxed text-muted">
                  {description}
                </p>
              )}
            </div>
            <Button variant="ghost" size="icon-sm" onClick={onClose} disabled={!dismissible} aria-label="Đóng">
              <X />
            </Button>
          </div>
          {children && <div className="min-h-0 flex-1 overflow-y-auto px-6 pb-3">{children}</div>}
          {footer && (
            <div className="flex flex-col-reverse gap-2.5 px-6 pt-4 pb-6 sm:flex-row sm:justify-end">
              {footer}
            </div>
          )}
        </div>
      )}
    </dialog>
  )
}

interface ConfirmDialogProps {
  open: boolean
  title: ReactNode
  description?: ReactNode
  children?: ReactNode
  confirmLabel?: string
  tone?: 'danger' | 'primary'
  loading?: boolean
  error?: string | null
  onConfirm(): void
  onClose(): void
}

export function ConfirmDialog({
  open,
  title,
  description,
  children,
  confirmLabel = 'Xác nhận',
  tone = 'danger',
  loading = false,
  error,
  onConfirm,
  onClose,
}: ConfirmDialogProps) {
  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title}
      description={description}
      dismissible={!loading}
      size="sm"
      footer={
        <>
          <Button onClick={onClose} disabled={loading}>
            Huỷ
          </Button>
          <Button variant={tone === 'danger' ? 'danger' : 'primary'} onClick={onConfirm} loading={loading}>
            {confirmLabel}
          </Button>
        </>
      }
    >
      {(children || error) && (
        <div className="space-y-3 pb-2 text-sm">
          {children}
          {error && <Alert tone="danger">{error}</Alert>}
        </div>
      )}
    </Modal>
  )
}
