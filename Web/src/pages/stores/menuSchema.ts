import { z } from 'zod'
import { validatePrice } from '../../lib/validators'

const price = z.string().superRefine((v, ctx) => {
  const message = validatePrice(v)
  if (message) ctx.addIssue({ code: 'custom', message })
})

// Khớp CreateRequest / UpdateRequest trong Server/internal/menu/dto.go
export const menuCreateSchema = z.object({
  food_name: z.string().trim().min(1, 'Nhập tên món ăn').max(255, 'Tên món tối đa 255 ký tự'),
  size: z.string().trim().min(1, 'Chọn kích cỡ món'),
  price,
  is_available: z.boolean(),
})
export type MenuCreateValues = z.infer<typeof menuCreateSchema>

export const menuEditSchema = z.object({ price, is_available: z.boolean() })
export type MenuEditValues = z.infer<typeof menuEditSchema>

export const SIZE_LABELS = { S: 'Nhỏ', M: 'Vừa', L: 'Lớn' } as const
