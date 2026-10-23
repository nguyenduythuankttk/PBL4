import type { ComponentType } from 'react'
import type { RouteObject } from 'react-router'
import { RequireAdmin } from './auth/RequireAdmin'
import { AdminLayout } from './components/layout/AdminLayout'
import { LoadingBlock } from './components/ui/Feedback'
import { RouteErrorPage } from './pages/RouteErrorPage'

// Mỗi trang tách thành 1 file JS riêng, chỉ tải khi mở trang đó
const page = <K extends string>(load: () => Promise<Record<K, ComponentType>>, name: K) =>
  async () => ({ Component: (await load())[name] })

const fallback = (
  <div className="grid min-h-dvh place-items-center">
    <LoadingBlock label="Đang tải trang…" />
  </div>
)

export const routes: RouteObject[] = [
  {
    errorElement: <RouteErrorPage />,
    hydrateFallbackElement: fallback,
    children: [
      { path: '/login', lazy: page(() => import('./pages/auth/LoginPage'), 'LoginPage') },
      {
        element: <RequireAdmin />,
        children: [
          {
            element: <AdminLayout />,
            children: [
              { index: true, lazy: page(() => import('./pages/DashboardPage'), 'DashboardPage') },
              { path: 'foods', lazy: page(() => import('./pages/foods/FoodsPage'), 'FoodsPage') },
              { path: 'foods/new', lazy: page(() => import('./pages/foods/FoodCreatePage'), 'FoodCreatePage') },
              { path: 'foods/:foodId', lazy: page(() => import('./pages/foods/FoodDetailPage'), 'FoodDetailPage') },
              { path: 'stores', lazy: page(() => import('./pages/stores/StoresPage'), 'StoresPage') },
              { path: 'stores/new', lazy: page(() => import('./pages/stores/StoreCreatePage'), 'StoreCreatePage') },
              { path: 'stores/:storeId', lazy: page(() => import('./pages/stores/StoreDetailPage'), 'StoreDetailPage') },
              { path: 'stores/:storeId/menu', lazy: page(() => import('./pages/stores/StoreMenuPage'), 'StoreMenuPage') },
              { path: 'live', lazy: page(() => import('./pages/scans/LivePage'), 'LivePage') },
              { path: 'devices', lazy: page(() => import('./pages/devices/DevicesPage'), 'DevicesPage') },
              { path: 'profile', lazy: page(() => import('./pages/ProfilePage'), 'ProfilePage') },
              { path: '*', lazy: page(() => import('./pages/NotFoundPage'), 'NotFoundPage') },
            ],
          },
        ],
      },
    ],
  },
]
