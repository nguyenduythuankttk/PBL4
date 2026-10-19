import { X } from 'lucide-react'
import { useEffect } from 'react'
import { NavLink } from 'react-router'
import { env } from '../../config/env'
import { useHealth } from '../../hooks/useHealth'
import { cn } from '../../lib/cn'
import { Button } from '../ui/Button'
import { Brand } from './Brand'
import { NAV_SECTIONS } from './navigation'
import { ThemeToggle } from './ThemeToggle'
import { UserMenu } from './UserMenu'

function ServerStatus() {
  const { data, isPending, isError } = useHealth()
  const host = env.apiOrigin.replace(/^https?:\/\//, '')
  const state = isPending ? 'checking' : isError || data?.status !== 'ok' ? 'down' : 'up'
  const label = { checking: 'Đang kiểm tra API…', down: 'API mất kết nối', up: 'API đang chạy' }[state]

  return (
    <div className="px-3 text-xs text-muted" role="status">
      <p className="flex items-center gap-2">
        <span
          className={cn(
            'size-1.5 shrink-0 rounded-full',
            state === 'up' && 'bg-success',
            state === 'down' && 'bg-danger',
            state === 'checking' && 'animate-pulse bg-line-strong',
          )}
          aria-hidden
        />
        <span className={cn(state === 'down' && 'font-medium text-danger')}>{label}</span>
        {state === 'up' && data && <span className="ml-auto tabular">{data.latencyMs} ms</span>}
      </p>
      <p className="mt-0.5 truncate pl-3.5 font-mono text-[11px] opacity-80" title={env.apiOrigin}>
        {host}
      </p>
    </div>
  )
}

function SidebarContent({ onNavigate }: { onNavigate?: () => void }) {
  return (
    <div className="flex h-full flex-col">
      <div className="flex h-20 shrink-0 items-center px-6">
        <Brand />
      </div>
      <nav className="flex-1 space-y-6 overflow-y-auto px-4 py-4" aria-label="Điều hướng chính">
        {NAV_SECTIONS.map((section) => (
          <div key={section.title}>
            <p className="mb-1.5 px-3 text-xs font-medium text-muted">{section.title}</p>
            <ul className="space-y-1">
              {section.items.map(({ to, label, icon: Icon, end }) => (
                <li key={to}>
                  <NavLink
                    to={to}
                    end={end}
                    viewTransition
                    onClick={onNavigate}
                    className={({ isActive }) =>
                      cn(
                        'group relative isolate flex min-h-11 items-center gap-3 rounded-full px-3.5 text-sm font-medium transition-[color,background-color,transform] duration-200 ease-soft active:scale-[0.98] motion-reduce:transform-none',
                        isActive ? 'text-fg' : 'text-muted hover:bg-fg/[0.04] hover:text-fg',
                      )
                    }
                  >
                    {({ isActive }) => (
                      <>
                        {/* nền mục đang chọn tách riêng để View Transition cho nó trượt sang mục mới (index.css: nav-pill) */}
                        {isActive && (
                          <span
                            className="absolute inset-0 -z-10 rounded-full bg-surface shadow-raised ring-1 ring-edge [view-transition-name:nav-pill]"
                            aria-hidden
                          />
                        )}
                        {/* chữ có tên riêng để nằm trên nền đang trượt (nhóm có tên vẽ đè lên phần còn lại của trang) */}
                        <span
                          className="flex items-center gap-3"
                          style={{ viewTransitionName: `nav-${to === '/' ? 'home' : to.slice(1)}` }}
                        >
                          <Icon
                            className={cn('size-[18px] shrink-0', isActive ? 'text-primary' : 'text-muted group-hover:text-fg')}
                            aria-hidden
                          />
                          {label}
                        </span>
                      </>
                    )}
                  </NavLink>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </nav>
      <div className="shrink-0 space-y-3 px-4 pt-3 pb-5">
        <ServerStatus />
        <div className="flex items-center gap-1 border-t border-line pt-3">
          <UserMenu placement="up" className="min-w-0 flex-1" />
          <ThemeToggle />
        </div>
      </div>
    </div>
  )
}

interface SidebarProps {
  mobileOpen: boolean
  onMobileClose(): void
}

export function Sidebar({ mobileOpen, onMobileClose }: SidebarProps) {
  useEffect(() => {
    if (!mobileOpen) return
    const onKey = (e: KeyboardEvent) => e.key === 'Escape' && onMobileClose()
    document.addEventListener('keydown', onKey)
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKey)
      document.body.style.overflow = ''
    }
  }, [mobileOpen, onMobileClose])

  return (
    <>
      {/* màn hình lớn: cố định bên trái */}
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-68 bg-canvas lg:block">
        <SidebarContent />
      </aside>

      {/* điện thoại / máy tính bảng: ngăn kéo */}
      <div className={cn('fixed inset-0 z-40 lg:hidden', !mobileOpen && 'pointer-events-none')} aria-hidden={!mobileOpen}>
        <div
          className={cn(
            'absolute inset-0 bg-[rgb(16_24_19/0.32)] transition-opacity duration-300 ease-soft',
            mobileOpen ? 'opacity-100' : 'opacity-0',
          )}
          onClick={onMobileClose}
        />
        <aside
          className={cn(
            'absolute inset-y-2 left-2 w-72 max-w-[85vw] rounded-panel bg-canvas shadow-float ring-1 ring-edge transition-[transform,opacity] duration-300 ease-soft',
            mobileOpen
              ? 'translate-x-0'
              : '-translate-x-[calc(100%+1rem)] motion-reduce:translate-x-0 motion-reduce:opacity-0',
          )}
          inert={!mobileOpen}
          aria-label="Menu điều hướng"
        >
          <Button
            variant="ghost"
            size="icon-sm"
            onClick={onMobileClose}
            className="absolute top-5.5 right-3"
            aria-label="Đóng menu"
          >
            <X />
          </Button>
          <SidebarContent onNavigate={onMobileClose} />
        </aside>
      </div>
    </>
  )
}
