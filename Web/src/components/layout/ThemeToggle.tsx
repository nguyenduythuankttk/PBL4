import { Monitor, Moon, Sun } from 'lucide-react'
import { switchTheme, useTheme, type ThemePreference } from '../../lib/theme'
import { Button } from '../ui/Button'

const ORDER: ThemePreference[] = ['light', 'dark', 'system']
const META = {
  light: { icon: Sun, label: 'Giao diện sáng' },
  dark: { icon: Moon, label: 'Giao diện tối' },
  system: { icon: Monitor, label: 'Theo hệ thống' },
} as const

export function ThemeToggle({ className }: { className?: string }) {
  const { preference } = useTheme()
  const next = ORDER[(ORDER.indexOf(preference) + 1) % ORDER.length]
  const { icon: Icon, label } = META[preference]

  return (
    <Button
      variant="ghost"
      size="icon"
      onClick={() => switchTheme(next)}
      aria-label={`${label}. Bấm để chuyển sang: ${META[next].label.toLowerCase()}`}
      title={label}
      className={className}
    >
      <Icon />
    </Button>
  )
}
