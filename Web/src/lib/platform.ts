/*
 * Nhận biết hệ điều hành và loại thiết bị, gắn lên <html> thành data-os / data-device
 * để CSS dùng, vd variant touch: (index.css) hoặc [data-os='ios'] khi cần sửa riêng cho iOS.
 * Bố cục co giãn theo bề rộng màn hình vẫn do breakpoint sm/md/lg lo; ở đây chỉ xử lý
 * những gì bề rộng không cho biết, vd iPhone tự phóng to trang khi ô nhập có chữ nhỏ hơn 16px.
 */

export type OS = 'ios' | 'android' | 'macos' | 'windows' | 'linux' | 'other'
export type Device = 'mobile' | 'tablet' | 'desktop'

interface NavigatorLike {
  userAgent: string
  platform?: string
  maxTouchPoints?: number
  userAgentData?: { platform?: string }
}

/** coarsePointer: con trỏ chính là ngón tay; shortSide: cạnh ngắn của màn hình (px) */
export function detectPlatform(nav: NavigatorLike, coarsePointer: boolean, shortSide: number): { os: OS; device: Device } {
  const ua = nav.userAgent
  const p = nav.userAgentData?.platform || nav.platform || ''
  // iPadOS 13+ tự báo là Mac, chỉ phân biệt được nhờ màn hình cảm ứng
  const os: OS =
    /iPhone|iPad|iPod/.test(ua) || (/Mac/.test(p) && (nav.maxTouchPoints ?? 0) > 1)
      ? 'ios'
      : /Android/i.test(ua)
        ? 'android'
        : /Mac/i.test(p)
          ? 'macos'
          : /Win/i.test(p)
            ? 'windows'
            : /Linux|CrOS/i.test(p)
              ? 'linux'
              : 'other'
  const device: Device = !coarsePointer ? 'desktop' : shortSide < 600 ? 'mobile' : 'tablet'
  return { os, device }
}

export function applyPlatform() {
  const { os, device } = detectPlatform(
    navigator,
    matchMedia('(pointer: coarse)').matches,
    Math.min(screen.width, screen.height),
  )
  document.documentElement.dataset.os = os
  document.documentElement.dataset.device = device
}
