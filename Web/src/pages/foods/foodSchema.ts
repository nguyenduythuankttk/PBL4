import { z } from 'zod'
import type { CreateFoodInput, Food, UpdateFoodInput } from '../../api/types'

// Khớp binding của CreateRequest / UpdateRequest trong Server/internal/food/dto.go
export const foodSchema = z.object({
  name: z.string().trim().min(1, 'Nhập tên món').max(255, 'Tên món tối đa 255 ký tự'),
  label: z.string().trim().min(1, 'Nhập label').max(255, 'Label tối đa 255 ký tự'),
  search_key: z
    .array(z.string().trim().min(1).max(255))
    .min(1, 'Thêm ít nhất 1 từ khoá tìm kiếm')
    .max(255, 'Tối đa 255 từ khoá'),
  // cột TEXT của MySQL giới hạn 65.535 byte
  description: z.string().max(20000, 'Mô tả tối đa 20.000 ký tự'),
  image_urls: z.array(z.httpUrl('URL ảnh không hợp lệ')).max(10, 'Tối đa 10 ảnh'),
  sizes: z.array(z.string().min(1)),
})

export const createFoodSchema = foodSchema.extend({
  image_urls: foodSchema.shape.image_urls.min(1, 'Thêm ít nhất 1 ảnh cho món'),
  sizes: foodSchema.shape.sizes.min(1, 'Chọn ít nhất 1 kích cỡ'),
})

export type FoodFormValues = z.infer<typeof foodSchema>

export const emptyFoodValues: FoodFormValues = {
  name: '',
  label: '',
  search_key: [],
  description: '',
  image_urls: [],
  sizes: [],
}

export function foodToValues(food: Food): FoodFormValues {
  return {
    name: food.name,
    label: food.label,
    search_key: food.search_key ?? [],
    description: food.description ?? '',
    image_urls: [],
    sizes: food.sizes ?? [],
  }
}

export function toCreateInput(v: FoodFormValues): CreateFoodInput {
  const description = v.description.trim()
  return {
    name: v.name,
    label: v.label,
    search_key: v.search_key,
    ...(description ? { description } : {}),
    image_urls: v.image_urls,
    sizes: v.sizes,
  }
}

/** PATCH chỉ gửi các trường đã thay đổi */
export function toUpdateInput(v: FoodFormValues, original: Food): UpdateFoodInput {
  const patch: UpdateFoodInput = {}
  if (v.name !== original.name) patch.name = v.name
  if (v.label !== original.label) patch.label = v.label
  const oldKeys = original.search_key ?? []
  if (v.search_key.length !== oldKeys.length || v.search_key.some((k, i) => k !== oldKeys[i])) {
    patch.search_key = v.search_key
  }
  const description = v.description.trim()
  if (description !== (original.description ?? '').trim()) patch.description = description
  return patch
}
