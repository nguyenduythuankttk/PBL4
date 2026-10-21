import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useNavigate } from 'react-router'
import { toast } from 'sonner'
import { createFood } from '../../api/foods'
import { queryKeys } from '../../api/queryKeys'
import { Card, CardBody } from '../../components/ui/Card'
import { PageHeader } from '../../components/ui/PageHeader'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'
import { rememberFood } from '../../lib/browserIndex'
import { FoodForm } from './FoodForm'
import { emptyFoodValues, toCreateInput } from './foodSchema'

export function FoodCreatePage() {
  useDocumentTitle('Thêm món')
  const navigate = useNavigate()
  const queryClient = useQueryClient()

  const create = useMutation({
    mutationFn: createFood,
    onSuccess: (food) => {
      queryClient.setQueryData(queryKeys.food(food.food_id), food)
      void queryClient.invalidateQueries({ queryKey: queryKeys.foodLists })
      rememberFood(food.food_id)
      toast.success(`Đã tạo món “${food.name}”`)
      navigate(`/foods/${food.food_id}`, { replace: true })
    },
  })

  return (
    <>
      <PageHeader
        back={{ to: '/foods', label: 'Món ăn' }}
        title="Thêm món mới"
        description="Món mới sẽ dùng được để nhận diện, tìm kiếm và thêm vào menu của các quán."
      />
      <Card className="max-w-4xl">
        <CardBody>
          <FoodForm
            defaultValues={emptyFoodValues}
            withImages
            submitLabel="Tạo món"
            onSubmit={async (values) => {
              await create.mutateAsync(toCreateInput(values))
            }}
            onCancel={() => navigate('/foods')}
          />
        </CardBody>
      </Card>
    </>
  )
}
