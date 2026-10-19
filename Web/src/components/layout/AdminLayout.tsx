import { Menu } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Outlet, ScrollRestoration } from 'react-router'
import { Button } from '../ui/Button'
import { BrandMark } from './Brand'
import { Sidebar } from './Sidebar'
import { UserMenu } from './UserMenu'

export function AdminLayout() {
  const [mobileOpen, setMobileOpen] = useState(false)
  const closeMobile = useCallback(() => setMobileOpen(false), [])

  return (
    <div className="min-h-dvh">
      <a
        href="#main"
        className="sr-only z-50 rounded-full bg-primary px-4 py-2 text-primary-fg focus:not-sr-only focus:fixed focus:top-3 focus:left-3"
      >
        Bỏ qua điều hướng
      </a>
      <Sidebar mobileOpen={mobileOpen} onMobileClose={closeMobile} />

      <div className="lg:pl-68">
        {/* thanh trên cùng chỉ có trên điện thoại / máy tính bảng; màn hình lớn dùng chân sidebar */}
        <header className="sticky top-0 z-20 flex h-16 items-center gap-2 bg-canvas/85 px-4 backdrop-blur-md sm:px-6 lg:hidden">
          <Button
            variant="ghost"
            size="icon"
            className="-ml-2"
            onClick={() => setMobileOpen(true)}
            aria-label="Mở menu"
            aria-expanded={mobileOpen}
          >
            <Menu />
          </Button>
          <BrandMark className="size-7" />
          <span className="font-display text-base font-extrabold text-fg">PBL4</span>
          <div className="ml-auto">
            <UserMenu />
          </div>
        </header>

        <main id="main" className="[view-transition-name:page] mx-auto w-full max-w-6xl px-4 pt-6 pb-16 sm:px-6 sm:pt-8 lg:px-10 lg:pt-12">
          <Outlet />
        </main>
        <ScrollRestoration />
      </div>
    </div>
  )
}
