import { Compass } from 'lucide-react'
import { ButtonLink } from '../components/ui/Button'
import { Card } from '../components/ui/Card'
import { EmptyState } from '../components/ui/Feedback'
import { useDocumentTitle } from '../hooks/useDocumentTitle'

export function NotFoundPage() {
  useDocumentTitle('Không tìm thấy trang')
  return (
    <Card>
      <EmptyState
        icon={Compass}
        title="Không tìm thấy trang"
        description="Đường dẫn không tồn tại hoặc đã bị thay đổi."
        action={<ButtonLink to="/" variant="primary">Về trang tổng quan</ButtonLink>}
      />
    </Card>
  )
}
