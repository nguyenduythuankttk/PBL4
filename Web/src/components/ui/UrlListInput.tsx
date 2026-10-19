import { Plus, Star, X } from 'lucide-react'
import { useState } from 'react'
import { z } from 'zod'
import { Button } from './Button'
import { Input } from './Field'
import { ImageThumb } from './ImageThumb'

interface UrlListInputProps {
  id: string
  value: string[]
  onChange(value: string[]): void
  max?: number
  disabled?: boolean
}

/** Danh sách URL ảnh: ảnh đầu tiên là ảnh bìa (backend đặt is_cover cho phần tử đầu) */
export function UrlListInput({ id, value, onChange, max = 10, disabled }: UrlListInputProps) {
  const [draft, setDraft] = useState('')
  const [error, setError] = useState<string | null>(null)

  const add = () => {
    const url = draft.trim()
    if (!url) return
    if (!z.httpUrl().safeParse(url).success) return setError('URL phải bắt đầu bằng http:// hoặc https://')
    if (value.includes(url)) return setError('URL này đã có trong danh sách')
    if (value.length >= max) return setError(`Tối đa ${max} ảnh`)
    onChange([...value, url])
    setDraft('')
    setError(null)
  }

  return (
    <div className="space-y-3">
      <div className="flex gap-2">
        <Input
          id={id}
          type="url"
          inputMode="url"
          placeholder="https://…/anh.jpg"
          value={draft}
          disabled={disabled || value.length >= max}
          invalid={!!error}
          aria-describedby={error ? `${id}-url-error` : undefined}
          onChange={(e) => {
            setDraft(e.target.value)
            setError(null)
          }}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              e.preventDefault()
              add()
            }
          }}
        />
        <Button onClick={add} disabled={disabled || !draft.trim()} icon={<Plus />}>
          Thêm
        </Button>
      </div>
      {error && (
        <p id={`${id}-url-error`} className="text-xs font-medium text-danger" role="alert">
          {error}
        </p>
      )}
      {value.length > 0 && (
        <ul className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
          {value.map((url, i) => (
            <li key={url} className="group relative overflow-hidden rounded-tile bg-surface shadow-raised ring-1 ring-edge">
              <ImageThumb src={url} alt={`Ảnh ${i + 1}`} className="aspect-[4/3]" />
              {i === 0 && (
                <span className="absolute top-2 left-2 inline-flex items-center gap-1 rounded-full bg-[rgb(16_24_19/0.62)] px-2 py-0.5 text-[11px] font-medium text-white backdrop-blur-sm">
                  <Star className="size-3" aria-hidden /> Ảnh bìa
                </span>
              )}
              <button
                type="button"
                onClick={() => onChange(value.filter((u) => u !== url))}
                disabled={disabled}
                className="absolute top-2 right-2 grid size-8 place-items-center rounded-full bg-[rgb(16_24_19/0.62)] text-white backdrop-blur-sm transition-colors duration-200 hover:bg-[rgb(16_24_19/0.85)]"
                aria-label={`Bỏ ảnh ${i + 1}`}
              >
                <X className="size-4" aria-hidden />
              </button>
              <p className="truncate px-2.5 py-1.5 text-[11px] text-muted" title={url}>
                {url}
              </p>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
