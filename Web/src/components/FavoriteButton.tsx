import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Heart } from 'lucide-react'
import { toast } from 'sonner'
import { errorMessage, isApiError } from '../api/errors'
import { deleteFavorite, getFavorite, saveFavorite } from '../api/favorites'
import { queryKeys } from '../api/queryKeys'
import type { TargetKind } from '../api/types'
import { Button } from './ui/Button'

export function FavoriteButton({ kind, id }: { kind: TargetKind; id: number }) {
  const queryClient = useQueryClient()
  const key = queryKeys.favorite(kind, id)
  const favorite = useQuery({
    queryKey: key,
    queryFn: async ({ signal }) => {
      try { return await getFavorite(kind, id, signal) }
      catch (error) { if (isApiError(error, 404)) return null; throw error }
    },
    retry: false,
  })
  const toggle = useMutation({
    mutationFn: () => favorite.data ? deleteFavorite(kind, id).then(() => null) : saveFavorite(kind, id),
    onSuccess: (data) => {
      queryClient.setQueryData(key, data)
      void queryClient.invalidateQueries({ queryKey: queryKeys.favorites })
      toast.success(data ? 'Đã lưu vào yêu thích' : 'Đã bỏ yêu thích')
    },
    onError: (error) => toast.error(errorMessage(error)),
  })
  if (favorite.error) return <Button onClick={() => favorite.refetch()} loading={favorite.isFetching} title={errorMessage(favorite.error)}>Tải lại yêu thích</Button>
  return <Button onClick={() => toggle.mutate()} loading={toggle.isPending || favorite.isPending}
    aria-pressed={!!favorite.data} icon={<Heart className={favorite.data ? 'fill-current' : undefined} />}>
    {favorite.data ? 'Đã yêu thích' : 'Yêu thích'}
  </Button>
}
