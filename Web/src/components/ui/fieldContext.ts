import { createContext, useContext } from 'react'

export interface FieldContextValue {
  id: string
  invalid: boolean
  describedBy?: string
}

export const FieldContext = createContext<FieldContextValue | null>(null)

export function useFieldContext() {
  return useContext(FieldContext)
}
