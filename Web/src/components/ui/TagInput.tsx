import { X } from 'lucide-react'
import { useState, type KeyboardEvent } from 'react'
import { cn } from '../../lib/cn'
import { useFieldContext } from './fieldContext'

interface TagInputProps {
  value: string[]
  onChange(value: string[]): void
  onBlur?(): void
  placeholder?: string
  maxTags?: number
  maxLength?: number
  disabled?: boolean
}

/** Nhập nhiều từ khoá: Enter hoặc dấu phẩy để thêm, Backspace ở ô trống để xoá từ cuối */
export function TagInput({ value, onChange, onBlur, placeholder, maxTags = 255, maxLength = 255, disabled }: TagInputProps) {
  const field = useFieldContext()
  const [draft, setDraft] = useState('')

  const add = (raw: string) => {
    const incoming = raw
      .split(',')
      .map((t) => t.trim())
      .filter(Boolean)
      .map((t) => t.slice(0, maxLength))
    if (!incoming.length) return
    const seen = new Set(value.map((t) => t.toLowerCase()))
    const next = [...value]
    for (const tag of incoming) {
      if (next.length >= maxTags) break
      if (!seen.has(tag.toLowerCase())) {
        seen.add(tag.toLowerCase())
        next.push(tag)
      }
    }
    onChange(next)
    setDraft('')
  }

  const onKeyDown = (e: KeyboardEvent<HTMLInputElement>) => {
    if ((e.key === 'Enter' || e.key === ',') && !e.nativeEvent.isComposing) {
      e.preventDefault()
      add(draft)
    } else if (e.key === 'Backspace' && !draft && value.length) {
      onChange(value.slice(0, -1))
    }
  }

  return (
    <div
      className={cn(
        'flex min-h-11 w-full flex-wrap items-center gap-1.5 rounded-tile border bg-surface px-2 py-2 shadow-[0_1px_1px_rgb(31_48_38/0.03)] transition-[background-color,border-color,box-shadow] duration-200 ease-soft focus-within:ring-4 focus-within:ring-ring/15',
        field?.invalid ? 'border-danger/70 focus-within:border-danger focus-within:ring-danger/15' : 'border-line-strong/70 hover:border-line-strong focus-within:border-ring',
        disabled && 'cursor-not-allowed bg-subtle opacity-70',
      )}
    >
      {value.map((tag) => (
        <span
          key={tag}
          className="inline-flex max-w-full items-center gap-1 rounded-full bg-primary-soft py-1 pr-1.5 pl-2.5 text-xs font-medium text-primary-soft-fg"
        >
          <span className="truncate">{tag}</span>
          <button
            type="button"
            onClick={() => onChange(value.filter((t) => t !== tag))}
            disabled={disabled}
            className="rounded-full p-0.5 transition-colors duration-200 hover:bg-primary/15"
            aria-label={`Xoá từ khoá ${tag}`}
          >
            <X className="size-3" aria-hidden />
          </button>
        </span>
      ))}
      <input
        id={field?.id}
        aria-invalid={field?.invalid || undefined}
        aria-describedby={field?.describedBy}
        value={draft}
        disabled={disabled}
        onChange={(e) => {
          const v = e.target.value
          if (v.includes(',')) add(v)
          else setDraft(v)
        }}
        onKeyDown={onKeyDown}
        onBlur={() => {
          if (draft.trim()) add(draft)
          onBlur?.()
        }}
        onPaste={(e) => {
          const text = e.clipboardData.getData('text')
          if (text.includes(',') || text.includes('\n')) {
            e.preventDefault()
            add(text.replace(/\n/g, ','))
          }
        }}
        placeholder={value.length ? '' : placeholder}
        className="h-7 min-w-32 flex-1 bg-transparent px-1 text-sm text-fg outline-none placeholder:text-muted/70"
      />
    </div>
  )
}
