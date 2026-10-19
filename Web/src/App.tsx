import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { CSSProperties } from 'react'
import { createBrowserRouter, RouterProvider } from 'react-router'
import { Toaster } from 'sonner'
import { ApiError } from './api/errors'
import { AuthProvider } from './auth/AuthProvider'
import { useTheme } from './lib/theme'
import { routes } from './routes'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
      // lỗi 4xx (không tìm thấy, không có quyền...) thử lại cũng vô ích
      retry: (count, err) => !(err instanceof ApiError && err.status >= 400 && err.status < 500) && count < 2,
      refetchOnWindowFocus: false,
    },
    mutations: { retry: false },
  },
})

const router = createBrowserRouter(routes)

// Thông báo dùng chung bảng màu của trang (biến CSS tự đổi theo sáng/tối) thay cho màu mặc định của sonner
const toasterStyle = {
  '--border-radius': 'var(--radius-tile)',
  '--normal-bg': 'var(--app-surface)',
  '--normal-text': 'var(--app-fg)',
  '--normal-border': 'var(--app-line)',
  '--success-bg': 'var(--app-success-soft)',
  '--success-text': 'var(--app-success)',
  '--success-border': 'transparent',
  '--error-bg': 'var(--app-danger-soft)',
  '--error-text': 'var(--app-danger)',
  '--error-border': 'transparent',
  '--warning-bg': 'var(--app-warning-soft)',
  '--warning-text': 'var(--app-warning)',
  '--warning-border': 'transparent',
  '--info-bg': 'var(--app-info-soft)',
  '--info-text': 'var(--app-info)',
  '--info-border': 'transparent',
} as CSSProperties

function ThemedToaster() {
  const { resolved } = useTheme()
  return (
    <Toaster
      theme={resolved}
      position="top-right"
      richColors
      closeButton
      duration={4000}
      style={toasterStyle}
      toastOptions={{ className: 'font-sans shadow-float' }}
    />
  )
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <RouterProvider router={router} />
      </AuthProvider>
      <ThemedToaster />
    </QueryClientProvider>
  )
}
