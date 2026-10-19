import { useSyncExternalStore } from 'react'

/**
 * Kho nhỏ lưu ở localStorage, có thể subscribe từ React, tự đồng bộ giữa các tab.
 * Dùng cho phiên đăng nhập và tiện ích phía trình duyệt (ID vừa mở...), không thay thế dữ liệu từ API.
 */
export interface LocalStore<T> {
  get(): T
  /** Đọc lại ngay từ localStorage, không chờ sự kiện storage (vd tab khác vừa ghi) */
  reload(): T
  set(next: T | ((prev: T) => T)): void
  subscribe(listener: () => void): () => void
}

export function createLocalStore<T>(key: string, fallback: T, parse: (raw: unknown) => T | null): LocalStore<T> {
  const listeners = new Set<() => void>()
  // localStorage bị chặn (vd chế độ riêng tư nghiêm ngặt): chỉ giữ trong bộ nhớ của tab
  let storageOk = true
  let state = fallback

  const load = (): T => {
    if (!storageOk) return state
    let raw: string | null
    try {
      raw = localStorage.getItem(key)
    } catch {
      storageOk = false
      return state
    }
    if (raw === null) return fallback
    try {
      return parse(JSON.parse(raw)) ?? fallback
    } catch {
      return fallback
    }
  }

  const publish = (next: T) => {
    if (JSON.stringify(next) === JSON.stringify(state)) return
    state = next
    listeners.forEach((l) => l())
  }

  const reload = () => {
    publish(load())
    return state
  }

  state = load()

  if (typeof window !== 'undefined') {
    window.addEventListener('storage', (e) => {
      if (e.key === key || e.key === null) reload()
    })
  }

  return {
    get: () => state,
    reload,
    set(next) {
      const value = typeof next === 'function' ? (next as (prev: T) => T)(state) : next
      try {
        localStorage.setItem(key, JSON.stringify(value))
      } catch {
        storageOk = false
      }
      publish(value)
    },
    subscribe(listener) {
      listeners.add(listener)
      return () => {
        listeners.delete(listener)
      }
    },
  }
}

export function useLocalStore<T>(store: LocalStore<T>): T {
  return useSyncExternalStore(store.subscribe, store.get, store.get)
}
