import { useQuery } from '@tanstack/react-query'
import { checkHealth } from '../api/health'
import { queryKeys } from '../api/queryKeys'

/** GET /health, kiểm tra lại mỗi phút */
export function useHealth() {
  return useQuery({
    queryKey: queryKeys.health,
    queryFn: ({ signal }) => checkHealth(signal),
    refetchInterval: 60_000,
    retry: false,
  })
}
