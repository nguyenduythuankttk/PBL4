import { zodResolver } from '@hookform/resolvers/zod'
import { Save } from 'lucide-react'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { ApiError, errorMessage } from '../../api/errors'
import { Button } from '../../components/ui/Button'
import { Alert } from '../../components/ui/Feedback'
import { Field, Input, Textarea } from '../../components/ui/Field'
import { TagInput } from '../../components/ui/TagInput'
import { UrlListInput } from '../../components/ui/UrlListInput'
import { foodSchema, type FoodFormValues } from './foodSchema'

interface FoodFormProps {
  defaultValues: FoodFormValues
  /** Ô nhập ảnh chỉ có khi tạo món (sửa món không đổi được danh sách ảnh qua PATCH) */
  withImages?: boolean
  submitLabel: string
  onSubmit(values: FoodFormValues): Promise<void>
  onCancel(): void
}

export function FoodForm({ defaultValues, withImages = false, submitLabel, onSubmit, onCancel }: FoodFormProps) {
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<FoodFormValues>({ resolver: zodResolver(foodSchema), defaultValues })

  const submit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      await onSubmit(values)
    } catch (err) {
      // label là cột unique: báo lỗi ngay tại ô nhập
      if (err instanceof ApiError && err.status === 409) {
        setError('label', { message: err.message }, { shouldFocus: true })
      } else {
        setFormError(errorMessage(err))
      }
    }
  })

  return (
    <form onSubmit={submit} noValidate className="space-y-5">
      {formError && <Alert tone="danger">{formError}</Alert>}

      <div className="grid gap-5 md:grid-cols-2">
        <Field id="food-name" label="Tên món" required error={errors.name?.message}>
          <Input placeholder="Phở bò" maxLength={255} {...register('name')} />
        </Field>
        <Field
          id="food-label"
          label="Label"
          required
          error={errors.label?.message}
          hint="Mã nhãn duy nhất, trùng với nhãn mô hình nhận diện trả về (vd: pho_bo)."
        >
          <Input placeholder="pho_bo" maxLength={255} spellCheck={false} className="font-mono" {...register('label')} />
        </Field>
      </div>

      <Field
        id="food-search-key"
        label="Từ khoá tìm kiếm"
        required
        error={errors.search_key?.message}
        hint="Nhấn Enter hoặc dấu phẩy để thêm. Dùng cho tìm kiếm món trong ứng dụng."
      >
        <Controller
          control={control}
          name="search_key"
          render={({ field }) => (
            <TagInput
              value={field.value}
              onChange={field.onChange}
              onBlur={field.onBlur}
              placeholder="pho, pho bo, bun pho…"
            />
          )}
        />
      </Field>

      <Field id="food-description" label="Mô tả" error={errors.description?.message}>
        <Textarea rows={4} placeholder="Giới thiệu ngắn về món ăn" {...register('description')} />
      </Field>

      {withImages && (
        <Field
          id="food-images"
          label="Ảnh món"
          error={errors.image_urls?.message}
          hint="Dán URL ảnh (http/https). Ảnh đầu tiên được dùng làm ảnh bìa."
        >
          <Controller
            control={control}
            name="image_urls"
            render={({ field }) => <UrlListInput id="food-images" value={field.value} onChange={field.onChange} />}
          />
        </Field>
      )}

      <div className="flex flex-col-reverse gap-2 border-t border-line pt-5 sm:flex-row sm:justify-end">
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
    </form>
  )
}
