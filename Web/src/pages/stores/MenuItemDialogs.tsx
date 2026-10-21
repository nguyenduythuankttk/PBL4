import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, Loader2 } from 'lucide-react'
import { useState } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { toast } from 'sonner'
import { ApiError, errorMessage, isApiError } from '../../api/errors'
import { listFoods, listSizes } from '../../api/foods'
import { createMenuItem, getMenuItem, updateMenuItem } from '../../api/menu'
import { queryKeys } from '../../api/queryKeys'
import type { MenuItem } from '../../api/types'
import { Button } from '../../components/ui/Button'
import { Alert, Badge, LoadingBlock } from '../../components/ui/Feedback'
import { Field, Input, Select, Switch } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useDebouncedValue } from '../../hooks/useDebouncedValue'
import { rememberFood } from '../../lib/browserIndex'
import { formatPrice } from '../../lib/format'
import { normalizePrice } from '../../lib/validators'
import {
  menuCreateSchema,
  menuEditSchema,
  type MenuCreateValues,
  type MenuEditValues,
} from './menuSchema'

function PricePreview({ value }: { value: string }) {
  const n = Number(normalizePrice(value))
  if (!value.trim() || !Number.isFinite(n) || n <= 0) return null
  return <span className="text-xs text-muted tabular">= {formatPrice(n)}</span>
}

// ================= thêm món vào menu =================

interface CreateProps {
  storeId: number
  open: boolean
  existing: MenuItem[]
  onClose(): void
}

export function MenuCreateDialog({ storeId, open, existing, onClose }: CreateProps) {
  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Thêm món vào menu"
      description="Mỗi món có thể bán nhiều size, mỗi size một giá."
      size="md"
    >
      {open && <MenuCreateForm storeId={storeId} existing={existing} onDone={onClose} />}
    </Modal>
  )
}

function MenuCreateForm({ storeId, existing, onDone }: { storeId: number; existing: MenuItem[]; onDone(): void }) {
  const queryClient = useQueryClient()
  const [formError, setFormError] = useState<string | null>(null)

  const {
    register,
    control,
    handleSubmit,
    setError,
    setValue,
    clearErrors,
    formState: { errors, isSubmitting },
  } = useForm<MenuCreateValues>({
    resolver: zodResolver(menuCreateSchema),
    defaultValues: { food_name: '', size: '', price: '', is_available: true },
  })

  const [foodNameText, price] = useWatch({ control, name: ['food_name', 'price'] })
  const foodName = foodNameText.trim()
  const search = useDebouncedValue(foodName, 350)
  const catalogQuery = { page: 1, size: 30, q: search }
  const catalog = useQuery({
    queryKey: queryKeys.foods(catalogQuery),
    queryFn: ({ signal }) => listFoods(catalogQuery, signal),
  })
  const sizes = useQuery({ queryKey: queryKeys.sizes, queryFn: ({ signal }) => listSizes(signal) })
  const suggestions = catalog.data?.items ?? []
  const matches = search === foodName
    ? suggestions.filter((f) => f.name.trim().toLowerCase() === foodName.toLowerCase())
    : []
  const food = matches.length === 1 ? matches[0] : undefined
  const sizeOptions = food?.sizes ?? sizes.data?.map((s) => s.code) ?? []

  const create = useMutation({
    mutationFn: (v: MenuCreateValues) =>
      createMenuItem(storeId, {
        food_name: v.food_name.trim(),
        size: v.size,
        price: normalizePrice(v.price),
        is_available: v.is_available,
      }),
  })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    if (food && existing.some((m) => m.food_id === food.food_id && m.size === values.size)) {
      setError('size', { message: `Món này đã có size ${values.size} trong menu, hãy sửa giá thay vì thêm mới.` })
      return
    }
    if (food && !food.sizes.includes(values.size)) {
      setError('size', { message: 'Chọn kích cỡ có sẵn của món ăn này.' }, { shouldFocus: true })
      return
    }
    try {
      const item = await create.mutateAsync(values)
      rememberFood(item.food_id)
      await queryClient.invalidateQueries({ queryKey: queryKeys.menu(storeId) })
      toast.success(`Đã thêm “${item.food_name}” (size ${item.size}) vào menu`)
      onDone()
    } catch (err) {
      if (err instanceof ApiError && ['food not found', 'multiple foods have this name', 'provide either food_name or food_id'].includes(err.code)) {
        setError('food_name', {
          message: err.code === 'food not found'
            ? 'Không tìm thấy tên món này. Chọn tên trong gợi ý hoặc tạo món ở mục Món ăn trước.'
            : err.message,
        }, { shouldFocus: true })
      } else if (err instanceof ApiError && ['menu item already exists', 'food is not sold in this size'].includes(err.code)) {
        setError('size', { message: err.message }, { shouldFocus: true })
      } else setFormError(errorMessage(err))
    }
  })

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-4 pb-3">
      {formError && <Alert tone="danger">{formError}</Alert>}

      <Field
        id="menu-food-name"
        label="Tên món ăn"
        required
        error={errors.food_name?.message}
        hint="Nhập đầy đủ tên món đã có trong danh mục hoặc chọn từ gợi ý."
      >
        <Input
          placeholder="Ví dụ: Bún bò Huế"
          maxLength={255}
          list="menu-food-suggestions"
          autoComplete="off"
          autoFocus
          disabled={isSubmitting}
          {...register('food_name', {
            onChange: () => {
              setValue('size', '', { shouldDirty: true })
              clearErrors(['food_name', 'size'])
              setFormError(null)
            },
          })}
        />
      </Field>
      <datalist id="menu-food-suggestions">
        {suggestions.map((f) => (
          <option key={f.food_id} value={f.name}>
            {f.label}
          </option>
        ))}
      </datalist>

      {foodName && (
        <div className="-mt-1 flex min-h-5 items-center gap-2 text-sm" aria-live="polite">
          {catalog.isFetching || search !== foodName ? (
            <>
              <Loader2 className="size-4 animate-spin text-muted" aria-hidden />
              <span className="text-muted">Đang tìm món ăn…</span>
            </>
          ) : food ? (
            <>
              <CheckCircle2 className="size-4 text-success" aria-hidden />
              <span className="font-medium text-fg">{food.name}</span>
              <Badge className="font-mono">{food.label}</Badge>
            </>
          ) : catalog.error ? (
            <span className="text-muted">Chưa tải được gợi ý. Bạn vẫn có thể nhập tên và thêm món.</span>
          ) : (
            <span className="text-muted">Chọn tên đầy đủ từ gợi ý. Hệ thống sẽ kiểm tra lại khi thêm món.</span>
          )}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2">
        <Field id="menu-size" label="Size" required error={errors.size?.message}>
          <Select {...register('size')} disabled={isSubmitting || !sizeOptions.length}>
            <option value="">Chọn kích cỡ</option>
            {sizeOptions.map((s) => (
              <option key={s} value={s}>
                {s}{sizes.data?.find((item) => item.code === s)?.name ? ` – ${sizes.data.find((item) => item.code === s)!.name}` : ''}
              </option>
            ))}
          </Select>
        </Field>
        <Field id="menu-price" label="Giá bán (VNĐ)" required error={errors.price?.message}>
          <Input inputMode="decimal" placeholder="45000" className="tabular" disabled={isSubmitting} {...register('price')} />
        </Field>
      </div>
      {sizes.error && !food && (
        <Alert tone="danger">
          Không tải được kích cỡ món ăn. <Button size="sm" onClick={() => sizes.refetch()} loading={sizes.isFetching}>Thử lại</Button>
        </Alert>
      )}
      <PricePreview value={price} />

      <Controller
        control={control}
        name="is_available"
        render={({ field }) => (
          <label className="flex items-center justify-between gap-4 rounded-tile bg-subtle/60 px-4 py-3.5">
            <span>
              <span className="block text-sm font-medium text-fg">Đang bán</span>
              <span className="block text-xs text-muted">Tắt nếu món tạm hết, người dùng vẫn thấy món trong menu.</span>
            </span>
            <Switch checked={field.value} onCheckedChange={field.onChange} label="Đang bán" disabled={isSubmitting} />
          </label>
        )}
      />

      <div className="flex flex-col-reverse gap-2 pt-2 sm:flex-row sm:justify-end">
        <Button onClick={onDone} disabled={isSubmitting}>
          Huỷ
        </Button>
        <Button type="submit" variant="primary" loading={isSubmitting}>
          Thêm vào menu
        </Button>
      </div>
    </form>
  )
}

// ================= sửa giá / trạng thái =================

interface EditProps {
  storeId: number
  item: MenuItem | null
  onClose(): void
}

export function MenuEditDialog({ storeId, item, onClose }: EditProps) {
  return (
    <Modal
      open={!!item}
      onClose={onClose}
      title="Sửa món trong menu"
      description={item ? `${item.food_name} · size ${item.size}` : undefined}
      size="sm"
    >
      {item && <MenuEditLoader storeId={storeId} item={item} onDone={onClose} />}
    </Modal>
  )
}

function MenuEditLoader({ storeId, item, onDone }: { storeId: number; item: MenuItem; onDone(): void }) {
  // Lấy bản mới nhất của dòng menu (GET /stores/:id/menu/:food_id/:size) trước khi sửa
  const fresh = useQuery({
    queryKey: queryKeys.menuItem(storeId, item.food_id, item.size),
    queryFn: ({ signal }) => getMenuItem(storeId, item.food_id, item.size, signal),
    retry: (count, err) => !isApiError(err, 404) && count < 1,
  })

  if (fresh.isPending) return <LoadingBlock className="py-10" label="Đang tải dữ liệu mới nhất…" />
  if (fresh.error) {
    return (
      <div className="space-y-4 pb-4">
        <Alert tone="danger">{errorMessage(fresh.error)}</Alert>
        <div className="flex justify-end">
          <Button onClick={onDone}>Đóng</Button>
        </div>
      </div>
    )
  }
  return <MenuEditForm storeId={storeId} item={fresh.data} onDone={onDone} />
}

function MenuEditForm({ storeId, item, onDone }: { storeId: number; item: MenuItem; onDone(): void }) {
  const queryClient = useQueryClient()
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    control,
    handleSubmit,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<MenuEditValues>({
    resolver: zodResolver(menuEditSchema),
    defaultValues: { price: item.price, is_available: item.is_available },
  })
  const price = useWatch({ control, name: 'price' })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    const input: { price?: string; is_available?: boolean } = {}
    if (Number(normalizePrice(values.price)) !== Number(item.price)) input.price = normalizePrice(values.price)
    if (values.is_available !== item.is_available) input.is_available = values.is_available
    if (!Object.keys(input).length) return onDone()
    try {
      const updated = await updateMenuItem(storeId, item.food_id, item.size, input)
      queryClient.setQueryData<MenuItem[]>(queryKeys.menu(storeId), (list) =>
        list?.map((m) => (m.food_id === updated.food_id && m.size === updated.size ? updated : m)),
      )
      queryClient.setQueryData(queryKeys.menuItem(storeId, item.food_id, item.size), updated)
      toast.success(`Đã cập nhật “${updated.food_name}” (size ${updated.size})`)
      onDone()
    } catch (err) {
      setFormError(errorMessage(err))
    }
  })

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-4 pb-3">
      {formError && <Alert tone="danger">{formError}</Alert>}
      <Field id="edit-price" label="Giá bán (VNĐ)" required error={errors.price?.message}>
        <Input inputMode="decimal" className="tabular" autoFocus {...register('price')} />
      </Field>
      <PricePreview value={price} />
      <Controller
        control={control}
        name="is_available"
        render={({ field }) => (
          <label className="flex items-center justify-between gap-4 rounded-tile bg-subtle/60 px-4 py-3.5">
            <span className="text-sm font-medium text-fg">Đang bán</span>
            <Switch checked={field.value} onCheckedChange={field.onChange} label="Đang bán" />
          </label>
        )}
      />
      <div className="flex flex-col-reverse gap-2 pt-2 sm:flex-row sm:justify-end">
        <Button onClick={onDone} disabled={isSubmitting}>
          Huỷ
        </Button>
        <Button type="submit" variant="primary" loading={isSubmitting} disabled={!isDirty}>
          Lưu thay đổi
        </Button>
      </div>
    </form>
  )
}
