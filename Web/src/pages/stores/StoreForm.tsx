import { zodResolver } from '@hookform/resolvers/zod'
import { Clock, ExternalLink, Images, LocateFixed, MapPin, Moon, Save, Store as StoreIcon } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { toast } from 'sonner'
import { ApiError, errorMessage } from '../../api/errors'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Alert } from '../../components/ui/Feedback'
import { Field, Input } from '../../components/ui/Field'
import { ImageUploadInput } from '../../components/ui/ImageUploadInput'
import { isOvernight, mapsUrl } from '../../lib/format'
import { CLOCK_RE } from '../../lib/validators'
import { storeSchema, type StoreFormValues } from './storeSchema'

function Section({ icon, title, description, children }: { icon: ReactNode; title: string; description?: string; children: ReactNode }) {
  return (
    <div className="grid gap-5 px-5 py-6 lg:grid-cols-[14rem_minmax(0,1fr)] lg:gap-8">
      <div>
        <h2 className="flex items-center gap-2 text-sm font-semibold text-fg [&_svg]:size-4 [&_svg]:text-muted">
          {icon}
          {title}
        </h2>
        {description && <p className="mt-1 text-xs text-muted">{description}</p>}
      </div>
      <div className="space-y-5">{children}</div>
    </div>
  )
}

interface StoreFormProps {
  defaultValues: StoreFormValues
  /** Ô nhập ảnh chỉ có khi tạo quán; quán đã có thì quản lý ảnh ở thẻ riêng */
  withImages?: boolean
  submitLabel: string
  onSubmit(values: StoreFormValues): Promise<void>
  onCancel(): void
}

export function StoreForm({ defaultValues, withImages = false, submitLabel, onSubmit, onCancel }: StoreFormProps) {
  const [formError, setFormError] = useState<string | null>(null)
  const [locating, setLocating] = useState(false)

  const {
    register,
    control,
    handleSubmit,
    setValue,
    setError,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<StoreFormValues>({ resolver: zodResolver(storeSchema), defaultValues })

  const [lat, lng, open, close] = useWatch({ control, name: ['latitude', 'longitude', 'open_time', 'close_time'] })
  const coordsValid =
    storeSchema.shape.latitude.safeParse(lat).success && storeSchema.shape.longitude.safeParse(lng).success
  const overnight = CLOCK_RE.test(open) && CLOCK_RE.test(close) && isOvernight(open, close)

  const submit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      await onSubmit(values)
    } catch (err) {
      // place_id là cột unique
      if (err instanceof ApiError && err.status === 409) {
        setError('place_id', { message: err.message }, { shouldFocus: true })
      } else {
        setFormError(errorMessage(err))
      }
    }
  })

  const fillMyLocation = () => {
    if (!navigator.geolocation) return toast.error('Trình duyệt không hỗ trợ lấy vị trí')
    setLocating(true)
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setValue('latitude', pos.coords.latitude.toFixed(6), { shouldValidate: true, shouldDirty: true })
        setValue('longitude', pos.coords.longitude.toFixed(6), { shouldValidate: true, shouldDirty: true })
        setLocating(false)
      },
      (err) => {
        setLocating(false)
        toast.error(err.code === err.PERMISSION_DENIED ? 'Bạn chưa cho phép truy cập vị trí' : 'Không lấy được vị trí hiện tại')
      },
      { enableHighAccuracy: true, timeout: 10_000 },
    )
  }

  return (
    <form onSubmit={submit} noValidate>
      <Card className="divide-y divide-line">
        {formError && (
          <div className="px-5 pt-5">
            <Alert tone="danger">{formError}</Alert>
          </div>
        )}

        <Section icon={<StoreIcon />} title="Thông tin chung" description="Tên và địa chỉ hiển thị trong ứng dụng.">
          <Field id="store-name" label="Tên quán" required error={errors.name?.message}>
            <Input placeholder="Phở Thìn Bờ Hồ" maxLength={255} {...register('name')} />
          </Field>
          <Field id="store-address" label="Địa chỉ" required error={errors.address?.message}>
            <Input placeholder="13 Lò Đúc, Hai Bà Trưng, Hà Nội" maxLength={255} {...register('address')} />
          </Field>
          <div className="grid gap-5 sm:grid-cols-2">
            <Field id="store-phone" label="Số điện thoại" error={errors.phone?.message}>
              <Input type="tel" inputMode="tel" placeholder="0901 234 567" maxLength={20} {...register('phone')} />
            </Field>
            <Field
              id="store-place-id"
              label="Google Place ID"
              error={errors.place_id?.message}
              hint="Không bắt buộc. Mỗi Place ID chỉ gắn với một quán."
            >
              <Input placeholder="ChIJ…" spellCheck={false} className="font-mono" {...register('place_id')} />
            </Field>
          </div>
        </Section>

        <Section icon={<MapPin />} title="Vị trí" description="Toạ độ dùng để tìm quán gần người dùng.">
          <div className="grid gap-5 sm:grid-cols-2">
            <Field id="store-lat" label="Vĩ độ (latitude)" required error={errors.latitude?.message}>
              <Input inputMode="decimal" placeholder="21.028511" className="tabular" {...register('latitude')} />
            </Field>
            <Field id="store-lng" label="Kinh độ (longitude)" required error={errors.longitude?.message}>
              <Input inputMode="decimal" placeholder="105.804817" className="tabular" {...register('longitude')} />
            </Field>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button size="sm" onClick={fillMyLocation} loading={locating} icon={<LocateFixed />}>
              Dùng vị trí hiện tại
            </Button>
            {coordsValid && (
              <a
                href={mapsUrl(Number(lat), Number(lng))}
                target="_blank"
                rel="noreferrer noopener"
                className="inline-flex h-9 items-center gap-1.5 rounded-full px-3.5 text-sm font-medium text-primary transition-colors duration-200 hover:bg-primary-soft"
              >
                <ExternalLink className="size-4" aria-hidden />
                Kiểm tra trên Google Maps
              </a>
            )}
          </div>
        </Section>

        <Section icon={<Clock />} title="Giờ mở cửa" description="Giờ đóng cửa sớm hơn giờ mở cửa nghĩa là quán mở qua đêm.">
          <div className="grid gap-5 sm:grid-cols-2">
            <Field id="store-open" label="Giờ mở cửa" required error={errors.open_time?.message}>
              <Input type="time" step={60} className="tabular" {...register('open_time')} />
            </Field>
            <Field id="store-close" label="Giờ đóng cửa" required error={errors.close_time?.message}>
              <Input type="time" step={60} className="tabular" {...register('close_time')} />
            </Field>
          </div>
          {overnight && (
            <p className="flex items-center gap-2 text-sm text-info">
              <Moon className="size-4" aria-hidden />
              Quán mở qua đêm: từ {open} hôm nay đến {close} sáng hôm sau.
            </p>
          )}
        </Section>

        {withImages && (
          <Section icon={<Images />} title="Ảnh quán" description="Không bắt buộc. Ảnh đầu tiên là ảnh bìa.">
            <Field id="store-images" label="Ảnh" hint="JPEG, PNG hoặc WebP, tối đa 5MB mỗi ảnh." error={errors.image_urls?.message}>
              <Controller
                control={control}
                name="image_urls"
                render={({ field }) => <ImageUploadInput id="store-images" value={field.value} onChange={field.onChange} />}
              />
            </Field>
          </Section>
        )}

        <div className="flex flex-col-reverse gap-2 px-5 py-4 sm:flex-row sm:justify-end">
          <Button onClick={onCancel} disabled={isSubmitting}>
            Huỷ
          </Button>
          <Button
            type="submit"
            variant="primary"
            loading={isSubmitting}
            disabled={!withImages && !isDirty}
            icon={<Save />}
          >
            {submitLabel}
          </Button>
        </div>
      </Card>
    </form>
  )
}
