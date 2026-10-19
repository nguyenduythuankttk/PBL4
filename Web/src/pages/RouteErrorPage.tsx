import { isRouteErrorResponse, useRouteError } from 'react-router'
import { Card } from '../components/ui/Card'
import { ErrorState } from '../components/ui/Feedback'
import { ButtonLink } from '../components/ui/Button'

/** Bắt lỗi render không mong muốn để không trắng cả trang */
export function RouteErrorPage() {
  const error = useRouteError()
  const message = isRouteErrorResponse(error)
    ? `${error.status} ${error.statusText}`
    : error instanceof Error
      ? error.message
      : 'Lỗi không xác định'
  if (import.meta.env.DEV) console.error(error)

  return (
    <div className="mx-auto max-w-2xl px-4 py-16">
      <Card>
        <ErrorState
          title="Trang gặp sự cố"
          message={message}
          onRetry={() => window.location.reload()}
          action={<ButtonLink to="/">Về trang tổng quan</ButtonLink>}
        />
      </Card>
    </div>
  )
}
