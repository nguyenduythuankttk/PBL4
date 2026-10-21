import { zodResolver } from '@hookform/resolvers/zod'
import { useQuery } from '@tanstack/react-query'
import { Save } from 'lucide-react'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { ApiError, errorMessage } from '../../api/errors'
import { listSizes } from '../../api/foods'
import { queryKeys } from '../../api/queryKeys'
import { Button } from '../../components/ui/Button'
import { Alert, ErrorState, LoadingBlock } from '../../components/ui/Feedback'
import { Field, Input, Textarea } from '../../components/ui/Field'
import { TagInput } from '../../components/ui/TagInput'
import { ImageUploadInput } from '../../components/ui/ImageUploadInput'
import { createFoodSchema, foodSchema, type FoodFormValues } from './foodSchema'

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
  } = useForm<FoodFormValues>({ resolver: zodResolver(withImages ? createFoodSchema : foodSchema), defaultValues })
  const sizes = useQuery({ queryKey: queryKeys.sizes, queryFn: ({ signal }) => listSizes(signal), enabled: withImages })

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
        <fieldset className="space-y-2" aria-describedby={errors.sizes ? 'food-sizes-error' : undefined}>
          <legend className="text-sm font-medium text-fg">Kích cỡ <span className="text-danger">*</span></legend>
          {sizes.isPending ? <LoadingBlock label="Đang tải kích cỡ…" /> : sizes.error ? (
            <ErrorState message={errorMessage(sizes.error)} onRetry={() => sizes.refetch()} retrying={sizes.isRefetching} />
          ) : !sizes.data?.length ? <Alert>Chưa có kích cỡ nào. Vui lòng thử lại sau.</Alert> : (
            <Controller control={control} name="sizes" render={({ field }) => (
              <div className="flex flex-wrap gap-3">
                {sizes.data.map((size) => (
                  <label key={size.code} className="flex min-h-11 cursor-pointer items-center gap-2 rounded-tile border border-line px-4 py-2">
                    <input type="checkbox" value={size.code} checked={field.value.includes(size.code)}
                      onBlur={field.onBlur}
                      onChange={(event) => field.onChange(event.target.checked ? [...field.value, size.code] : field.value.filter((code) => code !== size.code))} />
                    <span>{size.code} – {size.name}</span>
                  </label>
                ))}
              </div>
            )} />
          )}
          {errors.sizes && <p id="food-sizes-error" role="alert" className="text-sm text-danger">{errors.sizes.message}</p>}
        </fieldset>
      )}

      {withImages && (
        <Field
          id="food-images"
          label="Ảnh món"
          required
          error={errors.image_urls?.message}
          hint="JPEG, PNG hoặc WebP, tối đa 5MB mỗi ảnh. Ảnh đầu tiên được dùng làm ảnh bìa."
        >
          <Controller
            control={control}
            name="image_urls"
            render={({ field }) => <ImageUploadInput id="food-images" value={field.value} onChange={field.onChange} />}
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
          disabled={withImages ? !sizes.data?.length || !!sizes.error : !isDirty}
          icon={<Save />}
        >
          {submitLabel}
        </Button>
      </div>
    </form>
  )
}
