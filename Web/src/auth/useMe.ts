import { useQuery } from '@tanstack/react-query'
import { useEffect } from 'react'
import { toast } from 'sonner'
import { isApiError } from '../api/errors'
import { queryKeys } from '../api/queryKeys'
import { getMe } from '../api/users'
import { useAuth } from './AuthContext'

/** Hồ sơ của admin đang đăng nhập (GET /users/me) */
export function useMe() {
  const { isAuthenticated, logout } = useAuth()
  const query = useQuery({
    queryKey: queryKeys.me,
    queryFn: ({ signal }) => getMe(signal),
    enabled: isAuthenticated,
    staleTime: 5 * 60_000,
  })

  // Tài khoản đã bị xoá trong lúc còn phiên
  const deleted = isApiError(query.error, 404)
  useEffect(() => {
    if (!deleted) return
    toast.error('Tài khoản không còn tồn tại, vui lòng đăng nhập lại.')
    void logout()
  }, [deleted, logout])

  return query
}
