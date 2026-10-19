import { useEffect } from 'react'

export function useDocumentTitle(title: string) {
  useEffect(() => {
    document.title = title ? `${title} · PBL4 Admin` : 'PBL4 Admin'
  }, [title])
}
