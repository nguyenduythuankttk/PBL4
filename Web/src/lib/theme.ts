import { useEffect, useSyncExternalStore } from 'react'
import { createLocalStore } from './localStore'

export type ThemePreference = 'light' | 'dark' | 'system'

// cùng key với đoạn script trong index.html
export const themeStore = createLocalStore<ThemePreference>('pbl4.admin.theme', 'system', (v) =>
  v === 'light' || v === 'dark' || v === 'system' ? v : null,
)

const media = typeof window !== 'undefined' ? window.matchMedia?.('(prefers-color-scheme: dark)') : undefined

function subscribeSystem(cb: () => void) {
  media?.addEventListener('change', cb)
  return () => media?.removeEventListener('change', cb)
}

/**
 * Đổi giao diện. Trình duyệt hỗ trợ View Transitions thì cả trang chuyển màu một lượt (index.css: vt-theme);
 * class "dark" đổi ngay trong callback để ảnh chụp trạng thái mới đúng màu, không chờ React render.
 */
export function switchTheme(p: ThemePreference) {
  const root = document.documentElement
  const apply = () => {
    themeStore.set(p)
    root.classList.toggle('dark', p === 'dark' || (p === 'system' && !!media?.matches))
  }
  if (!document.startViewTransition || matchMedia('(prefers-reduced-motion: reduce)').matches) return apply()
  root.classList.add('vt-theme')
  document.startViewTransition(apply).finished.finally(() => root.classList.remove('vt-theme'))
}

export function useTheme() {
  const preference = useSyncExternalStore(themeStore.subscribe, themeStore.get, themeStore.get)
  const systemDark = useSyncExternalStore(subscribeSystem, () => !!media?.matches, () => false)
  const resolved: 'light' | 'dark' = preference === 'system' ? (systemDark ? 'dark' : 'light') : preference

  useEffect(() => {
    document.documentElement.classList.toggle('dark', resolved === 'dark')
  }, [resolved])

  return { preference, resolved }
}
