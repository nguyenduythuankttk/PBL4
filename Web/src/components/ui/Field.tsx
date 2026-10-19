import { ChevronDown } from 'lucide-react'
import type { ComponentProps, ReactNode } from 'react'
import { cn } from '../../lib/cn'
import { FieldContext, useFieldContext } from './fieldContext'

interface FieldProps {
  id: string
  label: ReactNode
  required?: boolean
  hint?: ReactNode
  error?: string
  className?: string
  children: ReactNode
}

/** Nhãn + ô nhập + gợi ý/lỗi. Input bên trong tự nhận id, aria-invalid, aria-describedby */
export function Field({ id, label, required, hint, error, className, children }: FieldProps) {
  const messageId = error ? `${id}-error` : hint ? `${id}-hint` : undefined
  return (
    <FieldContext.Provider value={{ id, invalid: !!error, describedBy: messageId }}>
      <div className={cn('flex min-w-0 flex-col gap-1.5', className)}>
        <label htmlFor={id} className="text-sm font-medium text-fg">
          {label}
          {required && (
            <span className="ml-0.5 text-danger" aria-hidden>
              *
            </span>
          )}
        </label>
        {children}
        {error ? (
          <p id={messageId} className="text-[13px] font-medium text-danger" role="alert">
            {error}
          </p>
        ) : hint ? (
          <p id={messageId} className="text-[13px] leading-relaxed text-muted">
            {hint}
          </p>
        ) : null}
      </div>
    </FieldContext.Provider>
  )
}

const control =
  'min-w-0 w-full border bg-surface text-sm text-fg touch:text-base shadow-[0_1px_1px_rgb(31_48_38/0.03)] transition-[background-color,border-color,box-shadow] duration-200 ease-soft placeholder:text-muted/80 focus-visible:outline-none focus-visible:ring-4 focus-visible:ring-ring/15 disabled:cursor-not-allowed disabled:bg-subtle disabled:opacity-70'
const borderFor = (invalid: boolean) =>
  invalid
    ? 'border-danger/70 focus-visible:border-danger focus-visible:ring-danger/15'
    : 'border-line-strong/70 hover:border-line-strong focus-visible:border-ring'

function useControlProps(id: string | undefined, invalid: boolean | undefined, describedBy: string | undefined) {
  const field = useFieldContext()
  const isInvalid = invalid ?? field?.invalid ?? false
  return {
    id: id ?? field?.id,
    isInvalid,
    'aria-invalid': isInvalid || undefined,
    'aria-describedby': describedBy ?? field?.describedBy,
  }
}

export interface InputProps extends ComponentProps<'input'> {
  invalid?: boolean
}

export function Input({ invalid, className, id, 'aria-describedby': describedBy, ...props }: InputProps) {
  const { isInvalid, ...aria } = useControlProps(id, invalid, describedBy)
  return <input className={cn(control, borderFor(isInvalid), 'h-11 rounded-full px-4.5', className)} {...aria} {...props} />
}

export interface TextareaProps extends ComponentProps<'textarea'> {
  invalid?: boolean
}

export function Textarea({ invalid, className, id, 'aria-describedby': describedBy, ...props }: TextareaProps) {
  const { isInvalid, ...aria } = useControlProps(id, invalid, describedBy)
  return (
    <textarea className={cn(control, borderFor(isInvalid), 'min-h-28 rounded-tile px-4 py-3 leading-relaxed', className)} {...aria} {...props} />
  )
}

export interface SelectProps extends ComponentProps<'select'> {
  invalid?: boolean
}

export function Select({ invalid, className, id, 'aria-describedby': describedBy, children, ...props }: SelectProps) {
  const { isInvalid, ...aria } = useControlProps(id, invalid, describedBy)
  return (
    <div className={cn('relative', className)}>
      <select
        className={cn(control, borderFor(isInvalid), 'h-11 appearance-none rounded-full pr-10 pl-4.5')}
        {...aria}
        {...props}
      >
        {children}
      </select>
      <ChevronDown
        className="pointer-events-none absolute top-1/2 right-3 size-4 -translate-y-1/2 text-muted"
        aria-hidden
      />
    </div>
  )
}

interface SwitchProps {
  checked: boolean
  onCheckedChange(checked: boolean): void
  disabled?: boolean
  id?: string
  label?: string
  className?: string
}

export function Switch({ checked, onCheckedChange, disabled, id, label, className }: SwitchProps) {
  const field = useFieldContext()
  return (
    <button
      type="button"
      role="switch"
      id={id ?? field?.id}
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={() => onCheckedChange(!checked)}
      className={cn(
        'relative inline-flex h-6 w-11 shrink-0 items-center rounded-full transition-colors duration-200 ease-soft disabled:cursor-not-allowed disabled:opacity-50',
        checked ? 'bg-primary' : 'bg-line-strong',
        className,
      )}
    >
      <span
        className={cn(
          'inline-block size-5 rounded-full bg-white shadow-[0_1px_3px_rgb(0_0_0/0.18)] transition-transform duration-200 ease-soft',
          checked ? 'translate-x-5.5' : 'translate-x-0.5',
        )}
      />
    </button>
  )
}
