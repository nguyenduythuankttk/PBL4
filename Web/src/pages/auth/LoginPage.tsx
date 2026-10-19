import { zodResolver } from '@hookform/resolvers/zod'
import { Eye, EyeOff, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Navigate, useLocation, type Location } from 'react-router'
import { toast } from 'sonner'
import { z } from 'zod'
import { errorMessage } from '../../api/errors'
import { useAuth } from '../../auth/AuthContext'
import { Brand, BrandMark } from '../../components/layout/Brand'
import { ThemeToggle } from '../../components/layout/ThemeToggle'
import { Button } from '../../components/ui/Button'
import { Alert } from '../../components/ui/Feedback'
import { Field, Input } from '../../components/ui/Field'
import { useDocumentTitle } from '../../hooks/useDocumentTitle'

const loginSchema = z.object({
  email: z.string().trim().min(1, 'Nhập email').pipe(z.email('Email không hợp lệ')),
  password: z.string().min(1, 'Nhập mật khẩu'),
})
type LoginValues = z.infer<typeof loginSchema>

export function LoginPage() {
  useDocumentTitle('Đăng nhập')
  const { isAuthenticated, login, endReason } = useAuth()
  const location = useLocation()
  const [formError, setFormError] = useState<string | null>(null)
  const [showPassword, setShowPassword] = useState(false)

  const from = (location.state as { from?: Location } | null)?.from
  const next = from ? `${from.pathname}${from.search}${from.hash}` : '/'

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<LoginValues>({ resolver: zodResolver(loginSchema), defaultValues: { email: '', password: '' } })

  if (isAuthenticated) return <Navigate to={next} replace />

  const onSubmit = handleSubmit(async ({ email, password }) => {
    setFormError(null)
    try {
      await login(email, password)
      toast.success('Đăng nhập thành công')
    } catch (err) {
      setFormError(errorMessage(err))
    }
  })

  const notice = formError

  return (
    <div className="relative flex min-h-dvh flex-col lg:grid lg:grid-cols-[minmax(0,1.15fr)_minmax(0,1fr)]">
      {/*
        Khay màu nhấn: trên điện thoại nằm phía trên, thẻ đăng nhập đè lên mép dưới;
        màn hình lớn thành nửa trái, thẻ nằm giữa nửa phải.
      */}
      <div
        className="absolute inset-x-2 top-2 h-[52dvh] min-h-80 overflow-hidden rounded-panel bg-primary sm:inset-x-3 sm:top-3 lg:inset-y-3 lg:right-auto lg:left-3 lg:h-auto lg:w-[calc(53.5%-0.75rem)]"
        aria-hidden
      >
        {/* chiếc bát của logo phóng to, mép trên cắt mất làn khói chỉ còn lòng bát */}
        <BrandMark
          inverse
          className="absolute -top-[clamp(10rem,45vw,20rem)] -right-[clamp(6rem,22vw,11rem)] size-[clamp(22rem,100vw,44rem)] opacity-[0.08]"
        />
      </div>

      <header className="relative flex items-center justify-between px-5 pt-5 sm:px-9 sm:pt-7 lg:absolute lg:px-12 lg:inset-x-0 lg:top-0">
        <Brand inverse tagline={false} />
        <ThemeToggle className="text-primary-fg hover:bg-primary-fg/10 lg:text-fg lg:hover:bg-fg/[0.05]" />
      </header>

      <div className="relative hidden flex-col justify-end px-12 pb-16 lg:flex xl:pb-20">
        <p className="max-w-xl font-display text-[clamp(3.25rem,5.6vw,5.5rem)] leading-[0.98] font-black tracking-[-0.035em] text-balance text-primary-fg">
          Quản trị món ăn & quán
        </p>
      </div>

      <main className="relative flex flex-1 flex-col items-center px-4 pt-6 pb-12 lg:justify-center lg:px-10 lg:pt-24 short:lg:pt-20 short:lg:pb-4">
        <p className="mb-8 w-full max-w-[420px] px-2 font-display text-[2.6rem] leading-[1] font-black tracking-[-0.03em] text-balance text-primary-fg sm:text-[3.25rem] lg:hidden">
          Quản trị món ăn & quán
        </p>
        <div className="w-full max-w-[420px]">
          <div className="rounded-card bg-surface px-6 py-8 shadow-float ring-1 ring-edge sm:px-9 sm:py-10 short:py-6">
            <h1 className="text-[1.75rem] leading-tight font-extrabold tracking-[-0.01em] text-fg">Đăng nhập quản trị</h1>
            <p className="mt-2 text-[15px] leading-relaxed text-muted">Dùng email và mật khẩu của tài khoản admin.</p>

            <div className="mt-6 space-y-3 short:mt-4">
              {endReason === 'expired' && !notice && (
                <Alert tone="warning" title="Phiên đăng nhập đã hết hạn">
                  Vui lòng đăng nhập lại để tiếp tục.
                </Alert>
              )}
              {endReason === 'forbidden' && !notice && (
                <Alert tone="danger" title="Không đủ quyền">
                  Tài khoản của bạn không còn quyền quản trị.
                </Alert>
              )}
              {notice && <Alert tone="danger">{notice}</Alert>}
            </div>

            <form onSubmit={onSubmit} noValidate className="mt-5 space-y-5 short:mt-4 short:space-y-4">
              <Field id="email" label="Email" error={errors.email?.message}>
                <Input
                  type="email"
                  autoComplete="username"
                  inputMode="email"
                  placeholder="admin@example.com"
                  autoFocus
                  {...register('email')}
                />
              </Field>
              <Field id="password" label="Mật khẩu" error={errors.password?.message}>
                <div className="relative">
                  <Input
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    className="pr-11"
                    {...register('password')}
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((v) => !v)}
                    className="absolute top-1/2 right-1 grid size-9 -translate-y-1/2 place-items-center rounded-full text-muted transition-colors duration-200 hover:bg-subtle hover:text-fg"
                    aria-label={showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'}
                    aria-pressed={showPassword}
                  >
                    {showPassword ? <EyeOff className="size-4" /> : <Eye className="size-4" />}
                  </button>
                </div>
              </Field>
              <Button type="submit" variant="primary" className="w-full" loading={isSubmitting}>
                {isSubmitting ? 'Đang đăng nhập…' : 'Đăng nhập'}
              </Button>
            </form>
          </div>

          <p className="mt-6 short:mt-4 flex items-start gap-2.5 px-2 text-[13px] leading-relaxed text-muted">
            <ShieldCheck className="mt-0.5 size-4 shrink-0" aria-hidden />
            Tài khoản đăng ký từ ứng dụng có vai trò người dùng thường và không truy cập được trang này.
          </p>
        </div>
      </main>
    </div>
  )
}
