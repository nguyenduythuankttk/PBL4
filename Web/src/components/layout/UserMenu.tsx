import { ChevronsUpDown, LogOut, UserRound } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { Link, useNavigate } from 'react-router'
import { toast } from 'sonner'
import { useAuth } from '../../auth/AuthContext'
import { useMe } from '../../auth/useMe'
import { cn } from '../../lib/cn'
import { Avatar } from '../ui/Avatar'

interface UserMenuProps {
  /** up: menu mở lên trên (đặt ở chân sidebar); down: mở xuống, nút chỉ có ảnh đại diện (thanh trên cùng) */
  placement?: 'up' | 'down'
  className?: string
}

export function UserMenu({ placement = 'down', className }: UserMenuProps) {
  const { logout } = useAuth()
  const { data: me } = useMe()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const rootRef = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const onPointer = (e: PointerEvent) => {
      if (!rootRef.current?.contains(e.target as Node)) setOpen(false)
    }
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && setOpen(false)
    document.addEventListener('pointerdown', onPointer)
    document.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onPointer)
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  const handleLogout = async () => {
    setOpen(false)
    await logout()
    toast.success('Đã đăng xuất')
    navigate('/login', { replace: true })
  }

  const name = me?.username ?? 'Quản trị viên'

  return (
    <div ref={rootRef} className={cn('relative', className)}>
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        aria-haspopup="menu"
        aria-expanded={open}
        aria-label={placement === 'down' ? `Tài khoản: ${name}` : undefined}
        className={cn(
          'flex min-h-11 items-center gap-2.5 rounded-full transition-colors duration-200 hover:bg-fg/[0.05]',
          placement === 'up' ? 'w-full py-1.5 pr-2.5 pl-1.5 text-left' : 'p-1.5',
          open && 'bg-fg/[0.05]',
        )}
      >
        <Avatar name={name} url={me?.avatar_url} className={placement === 'up' ? 'size-9' : undefined} />
        {placement === 'up' && (
          <>
            <span className="min-w-0 flex-1 leading-tight">
              <span className="block truncate text-sm font-medium text-fg">{name}</span>
              <span className="block truncate text-xs text-muted">{me?.email ?? 'Quản trị viên'}</span>
            </span>
            <ChevronsUpDown className="size-4 shrink-0 text-muted" aria-hidden />
          </>
        )}
      </button>

      {open && (
        <div
          role="menu"
          className={cn(
            'absolute z-50 w-64 animate-menu-in overflow-hidden rounded-card bg-surface p-1.5 shadow-float ring-1 ring-edge',
            placement === 'up' ? 'bottom-full left-0 mb-2 origin-bottom-left' : 'top-full right-0 mt-2 origin-top-right',
          )}
        >
          {placement === 'down' && (
            <div className="px-3.5 pt-2.5 pb-2">
              <p className="truncate text-sm font-semibold text-fg">{name}</p>
              <p className="truncate text-xs text-muted">{me?.email ?? '—'}</p>
            </div>
          )}
          <Link
            to="/profile"
            viewTransition
            role="menuitem"
            onClick={() => setOpen(false)}
            className="flex min-h-11 items-center gap-2.5 rounded-full px-3.5 text-sm text-fg transition-colors duration-200 hover:bg-subtle"
          >
            <UserRound className="size-4 text-muted" aria-hidden /> Hồ sơ của tôi
          </Link>
          <button
            type="button"
            role="menuitem"
            onClick={handleLogout}
            className="flex min-h-11 w-full items-center gap-2.5 rounded-full px-3.5 text-sm text-danger transition-colors duration-200 hover:bg-danger-soft"
          >
            <LogOut className="size-4" aria-hidden /> Đăng xuất
          </button>
        </div>
      )}
    </div>
  )
}
