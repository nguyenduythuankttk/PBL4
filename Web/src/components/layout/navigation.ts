import { Cpu, LayoutDashboard, ScanEye, Soup, Store, UserRound, type LucideIcon } from 'lucide-react'

export interface NavItem {
  to: string
  label: string
  icon: LucideIcon
  end?: boolean
}

export const NAV_SECTIONS: { title: string; items: NavItem[] }[] = [
  {
    title: 'Quản lý',
    items: [
      { to: '/', label: 'Tổng quan', icon: LayoutDashboard, end: true },
      { to: '/live', label: 'Camera nhận diện', icon: ScanEye },
      { to: '/foods', label: 'Món ăn', icon: Soup },
      { to: '/stores', label: 'Quán ăn & menu', icon: Store },
      { to: '/devices', label: 'Thiết bị ESP', icon: Cpu },
    ],
  },
  {
    title: 'Tài khoản',
    items: [{ to: '/profile', label: 'Hồ sơ của tôi', icon: UserRound }],
  },
]
