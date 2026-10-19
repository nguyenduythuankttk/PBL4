import { z } from 'zod'
import { MENU_SIZES } from '../../api/types'
import { parsePositiveInt, validatePrice } from '../../lib/validators'

const price = z.string().superRefine((v, ctx) => {
  const message = validatePrice(v)
  if (message) ctx.addIssue({ code: 'custom', message })
})

// Khớp CreateRequest / UpdateRequest trong Server/internal/menu/dto.go
export const menuCreateSchema = z.object({
  food_id: z.string().trim().refine((v) => parsePositiveInt(v) !== null, 'Nhập ID món (số nguyên dương)'),
  size: z.enum(MENU_SIZES, { error: 'Chọn size S, M hoặc L' }),
  price,
  is_available: z.boolean(),
})
export type MenuCreateValues = z.infer<typeof menuCreateSchema>

export const menuEditSchema = z.object({ price, is_available: z.boolean() })
export type MenuEditValues = z.infer<typeof menuEditSchema>

export const SIZE_LABELS = { S: 'Nhỏ', M: 'Vừa', L: 'Lớn' } as const
