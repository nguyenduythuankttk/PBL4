import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { toast } from 'sonner'
import { queryKeys } from '../../api/queryKeys'
import { createStore } from '../../api/stores'
import { PageHeader } from '../../components/ui/PageHeader'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { StoreForm } from './StoreForm'
import { emptyStoreValues, toCreateStoreInput } from './storeSchema'

export function StoreCreatePage() {
  useDocumentTitle('Thêm quán')
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const create = useMutation({
    mutationFn: createStore,
    onSuccess: (store) => {
      queryClient.setQueryData(queryKeys.store(store.store_id), store)
      void queryClient.invalidateQueries({ queryKey: queryKeys.allStores })
      toast.success(`Đã tạo quán “${store.name}”`)
      navigate(`/stores/${store.store_id}`, { replace: true })
    },
  })

  return (
    <>
      <PageHeader
        back={{ to: '/stores', label: 'Quán ăn' }}
        title="Thêm quán mới"
        description="Sau khi tạo, bạn có thể thêm ảnh và món vào menu của quán."
      />
      <StoreForm
        defaultValues={emptyStoreValues}
        withImages
        submitLabel="Tạo quán"
        onSubmit={async (values) => {
          await create.mutateAsync(toCreateStoreInput(values))
        }}
        onCancel={() => navigate('/stores')}
      />
    </>
  )
}
