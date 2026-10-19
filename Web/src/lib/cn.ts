import { clsx, type ClassValue } from 'clsx'
import { twMerge } from 'tailwind-merge'

/** Ghép class có điều kiện; class truyền sau ghi đè class xung đột trước đó (vd: hidden đè inline-flex) */
export function cn(...inputs: ClassValue[]) {
  return twMerge(clsx(inputs))
}
