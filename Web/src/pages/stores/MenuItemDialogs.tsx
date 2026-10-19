import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, CircleAlert, Loader2 } from 'lucide-react'
import { useState } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { toast } from 'sonner'
import { ApiError, errorMessage, isApiError } from '../../api/errors'
import { getFood } from '../../api/foods'
import { createMenuItem, getMenuItem, updateMenuItem } from '../../api/menu'
import { queryKeys } from '../../api/queryKeys'
import { MENU_SIZES, type Food, type MenuItem } from '../../api/types'
import { Button } from '../../components/ui/Button'
import { Alert, Badge, LoadingBlock } from '../../components/ui/Feedback'
import { Field, Input, Select, Switch } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { useDebouncedValue } from '../../hooks/useDebouncedValue'
import { rememberFood, recentFoodIds } from '../../lib/browserIndex'
import { formatPrice } from '../../lib/format'
import { useLocalStore } from '../../lib/localStore'
import { normalizePrice, parsePositiveInt } from '../../lib/validators'
import {
  menuCreateSchema,
  menuEditSchema,
  SIZE_LABELS,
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
  const recentIds = useLocalStore(recentFoodIds)
  const [formError, setFormError] = useState<string | null>(null)

  const {
    register,
    control,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<MenuCreateValues>({
    resolver: zodResolver(menuCreateSchema),
    defaultValues: { food_id: '', size: 'M', price: '', is_available: true },
  })

  const [foodIdText, price] = useWatch({ control, name: ['food_id', 'price'] })
  const foodId = parsePositiveInt(useDebouncedValue(foodIdText, 350))

  // Kiểm tra món tồn tại và hiện tên món ngay khi nhập ID
  const food = useQuery({
    queryKey: queryKeys.food(foodId ?? 0),
    queryFn: ({ signal }) => getFood(foodId!, signal),
    enabled: foodId !== null,
    retry: (count, err) => !isApiError(err, 404) && count < 1,
    staleTime: 60_000,
  })
  const foodMissing = foodId !== null && isApiError(food.error, 404)

  // Gợi ý: món đã mở gần đây có sẵn trong cache
  const suggestions = recentIds
    .map((id) => queryClient.getQueryData<Food>(queryKeys.food(id)))
    .filter((f): f is Food => !!f)

  const create = useMutation({
    mutationFn: (v: MenuCreateValues) =>
      createMenuItem(storeId, {
        food_id: parsePositiveInt(v.food_id)!,
        size: v.size,
        price: normalizePrice(v.price),
        is_available: v.is_available,
      }),
  })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    const id = parsePositiveInt(values.food_id)!
    if (existing.some((m) => m.food_id === id && m.size === values.size)) {
      setError('size', { message: `Món này đã có size ${values.size} trong menu, hãy sửa giá thay vì thêm mới.` })
      return
    }
    if (foodMissing) {
      setError('food_id', { message: `Không tìm thấy món #${id}` }, { shouldFocus: true })
      return
    }
    try {
      const item = await create.mutateAsync(values)
      rememberFood(item.food_id)
      await queryClient.invalidateQueries({ queryKey: queryKeys.menu(storeId) })
      toast.success(`Đã thêm “${item.food_name}” (size ${item.size}) vào menu`)
      onDone()
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) setError('size', { message: err.message })
      else if (err instanceof ApiError && err.code === 'food not found') setError('food_id', { message: err.message })
      else setFormError(errorMessage(err))
    }
  })

  return (
    <form onSubmit={onSubmit} noValidate className="space-y-4 pb-3">
      {formError && <Alert tone="danger">{formError}</Alert>}

      <Field
        id="menu-food-id"
        label="ID món"
        required
        error={errors.food_id?.message}
        hint="Xem ID ở trang Món ăn. Có thể chọn nhanh từ các món đã mở gần đây."
      >
        <Input
          inputMode="numeric"
          placeholder="Ví dụ: 5"
          list="menu-food-suggestions"
          autoComplete="off"
          autoFocus
          {...register('food_id')}
        />
      </Field>
      <datalist id="menu-food-suggestions">
        {suggestions.map((f) => (
          <option key={f.food_id} value={String(f.food_id)}>
            {f.name}
          </option>
        ))}
      </datalist>

      {foodId !== null && (
        <div className="-mt-1 flex min-h-5 items-center gap-2 text-sm" aria-live="polite">
          {food.isFetching && !food.data ? (
            <>
              <Loader2 className="size-4 animate-spin text-muted" aria-hidden />
              <span className="text-muted">Đang kiểm tra món #{foodId}…</span>
            </>
          ) : food.data ? (
            <>
              <CheckCircle2 className="size-4 text-success" aria-hidden />
              <span className="font-medium text-fg">{food.data.name}</span>
              <Badge className="font-mono">{food.data.label}</Badge>
            </>
          ) : foodMissing ? (
            <>
              <CircleAlert className="size-4 text-danger" aria-hidden />
              <span className="text-danger">Không tìm thấy món #{foodId}</span>
            </>
          ) : food.error ? (
            <span className="text-danger">{errorMessage(food.error)}</span>
          ) : null}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2">
        <Field id="menu-size" label="Size" required error={errors.size?.message}>
          <Select {...register('size')}>
            {MENU_SIZES.map((s) => (
              <option key={s} value={s}>
                {s} – {SIZE_LABELS[s]}
              </option>
            ))}
          </Select>
        </Field>
        <Field id="menu-price" label="Giá bán (VNĐ)" required error={errors.price?.message}>
          <Input inputMode="decimal" placeholder="45000" className="tabular" {...register('price')} />
        </Field>
      </div>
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
            <Switch checked={field.value} onCheckedChange={field.onChange} label="Đang bán" />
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
