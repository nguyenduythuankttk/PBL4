import { Star, Upload, X } from 'lucide-react'
import { useRef, useState } from 'react'
import { IMAGE_TYPES, imageFilesError, uploadImage } from '../../api/client'
import { errorMessage } from '../../api/errors'
import { Button } from './Button'
import { ImageThumb } from './ImageThumb'

interface ImageUploadInputProps {
  id: string
  value: string[]
  onChange(value: string[]): void
  max?: number
  disabled?: boolean
  /** đánh dấu ảnh đầu là ảnh bìa (món / quán) */
  cover?: boolean
}

/**
 * Chọn ảnh từ máy: tải ngay lên server (POST /uploads → R2), giữ lại link để gửi vào image_urls.
 * Ảnh đầu tiên là ảnh bìa (backend đặt is_cover cho phần tử đầu).
 * ponytail: ảnh đã tải mà form bị huỷ sẽ nằm lại trên R2; cần dọn thì thêm job xoá file không gắn DB
 */
export function ImageUploadInput({ id, value, onChange, max = 10, disabled, cover = true }: ImageUploadInputProps) {
  const [uploading, setUploading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const fileInput = useRef<HTMLInputElement>(null)

  const onFiles = async (list: FileList | null) => {
    const files = Array.from(list ?? [])
    if (fileInput.current) fileInput.current.value = '' // chọn lại cùng file vẫn kích hoạt onChange
    if (!files.length) return
    const invalid = imageFilesError(files, max - value.length)
    setError(invalid)
    if (invalid) return
    setUploading(true)
    const urls: string[] = []
    try {
      // tuần tự để giữ đúng thứ tự đã chọn (ảnh đầu là ảnh bìa)
      for (const file of files) urls.push(await uploadImage(file))
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      if (urls.length) onChange([...value, ...urls])
      setUploading(false)
    }
  }

  return (
    <div className="space-y-3">
      <input
        ref={fileInput}
        id={id}
        type="file"
        accept={IMAGE_TYPES.join(',')}
        multiple
        hidden
        onChange={(e) => void onFiles(e.target.files)}
      />
      <Button
        loading={uploading}
        disabled={disabled || value.length >= max}
        icon={<Upload />}
        onClick={() => fileInput.current?.click()}
      >
        {value.length >= max ? `Đã đủ ${max} ảnh` : 'Tải ảnh lên'}
      </Button>
      {error && (
        <p className="text-xs font-medium text-danger" role="alert">
          {error}
        </p>
      )}
      {value.length > 0 && (
        <ul className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-4">
          {value.map((url, i) => (
            <li key={url} className="group relative overflow-hidden rounded-tile bg-surface shadow-raised ring-1 ring-edge">
              <ImageThumb src={url} alt={`Ảnh ${i + 1}`} className="aspect-[4/3]" />
              {cover && i === 0 && (
                <span className="absolute top-2 left-2 inline-flex items-center gap-1 rounded-full bg-[rgb(16_24_19/0.62)] px-2 py-0.5 text-[11px] font-medium text-white backdrop-blur-sm">
                  <Star className="size-3" aria-hidden /> Ảnh bìa
                </span>
              )}
              <button
                type="button"
                onClick={() => onChange(value.filter((u) => u !== url))}
                disabled={disabled || uploading}
                className="absolute top-2 right-2 grid size-8 place-items-center rounded-full bg-[rgb(16_24_19/0.62)] text-white backdrop-blur-sm transition-colors duration-200 hover:bg-[rgb(16_24_19/0.85)]"
                aria-label={`Bỏ ảnh ${i + 1}`}
              >
                <X className="size-4" aria-hidden />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
