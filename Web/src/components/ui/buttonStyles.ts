import { cn } from '../../lib/cn'

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger' | 'danger-ghost'
export type ButtonSize = 'sm' | 'md' | 'icon' | 'icon-sm'

/*
 * Quy ước bo góc: nút, badge, ô nhập 1 dòng bo tròn hẳn; còn lại theo 3 bậc rounded-tile / card / panel (index.css).
 * Nút đặc có một vệt sáng mảnh ở mép trên để trông "có khối" thay vì phẳng lì.
 */
const base =
  'inline-flex shrink-0 items-center justify-center gap-2 rounded-full font-medium whitespace-nowrap transition-[color,background-color,box-shadow,transform] duration-200 ease-soft active:scale-[0.97] motion-reduce:transform-none select-none disabled:pointer-events-none disabled:opacity-50 [&_svg]:size-4 [&_svg]:shrink-0'

const variants: Record<ButtonVariant, string> = {
  primary:
    'bg-primary text-primary-fg shadow-[inset_0_1px_0_rgb(255_255_255/0.14),0_1px_2px_rgb(20_50_36/0.18)] hover:bg-primary-hover',
  secondary: 'bg-surface text-fg shadow-raised ring-1 ring-edge hover:bg-subtle',
  ghost: 'text-fg hover:bg-fg/[0.05]',
  danger:
    'bg-danger-solid text-white shadow-[inset_0_1px_0_rgb(255_255_255/0.14),0_1px_2px_rgb(80_20_10/0.2)] hover:bg-danger-solid-hover',
  'danger-ghost': 'text-danger hover:bg-danger-soft',
}

const sizes: Record<ButtonSize, string> = {
  sm: 'h-9 px-4 text-sm',
  md: 'h-11 px-5 text-sm',
  icon: 'size-11',
  'icon-sm': 'size-9',
}

export function buttonClasses(variant: ButtonVariant = 'secondary', size: ButtonSize = 'md', className?: string) {
  return cn(base, variants[variant], sizes[size], className)
}
