import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Camera, Mail, Phone, Save, ShieldCheck } from 'lucide-react'
import { useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { IMAGE_TYPES, imageFilesError } from '../api/client'
import { errorMessage } from '../api/errors'
import { queryKeys } from '../api/queryKeys'
import type { Profile, UpdateProfileInput } from '../api/types'
import { updateAvatar, updateMe } from '../api/users'
import { useMe } from '../auth/useMe'
import { Avatar } from '../components/ui/Avatar'
import { Button } from '../components/ui/Button'
import { Card, CardBody, CardHeader } from '../components/ui/Card'
import { Alert, Badge, ErrorState, Skeleton } from '../components/ui/Feedback'
import { Field, Input } from '../components/ui/Field'
import { PageHeader } from '../components/ui/PageHeader'
import { useDocumentTitle } from '../hooks/useDocumentTitle'
import { E164_RE } from '../lib/validators'

// Khớp UpdateRequest trong Server/internal/user/dto.go
const profileSchema = z.object({
  username: z.string().trim().min(3, 'Tên tối thiểu 3 ký tự').max(255, 'Tên tối đa 255 ký tự'),
  email: z.string().trim().min(1, 'Nhập email').pipe(z.email('Email không hợp lệ')),
  phone: z
    .string()
    .trim()
    .refine((v) => !v || E164_RE.test(v), 'Dùng định dạng quốc tế, ví dụ +84901234567'),
})
type ProfileValues = z.infer<typeof profileSchema>

const toValues = (p: Profile): ProfileValues => ({
  username: p.username,
  email: p.email,
  phone: p.phone ?? '',
})

export function ProfilePage() {
  useDocumentTitle('Hồ sơ của tôi')
  const { data: me, error, isPending, refetch, isRefetching } = useMe()

  return (
    <>
      <PageHeader title="Hồ sơ của tôi" description="Thông tin tài khoản quản trị đang đăng nhập." />
      {isPending ? (
        <div className="grid gap-6 lg:grid-cols-[20rem_minmax(0,1fr)]">
          <Skeleton className="h-64 rounded-card" />
          <Skeleton className="h-96 rounded-card" />
        </div>
      ) : error || !me ? (
        <Card>
          <ErrorState message={errorMessage(error)} onRetry={() => refetch()} retrying={isRefetching} />
        </Card>
      ) : (
        <div className="grid gap-6 lg:grid-cols-[20rem_minmax(0,1fr)] lg:items-start">
          <Card>
            <CardBody className="flex flex-col items-center text-center">
              <Avatar name={me.username} url={me.avatar_url} className="size-20 text-xl" />
              <AvatarUpload />
              <p className="mt-4 font-display text-xl font-extrabold text-fg">{me.username}</p>
              <Badge tone="primary" className="mt-2">
                <ShieldCheck className="size-3.5" aria-hidden /> {me.role === 'admin' ? 'Quản trị viên' : me.role}
              </Badge>
              <dl className="mt-6 w-full space-y-3 border-t border-line pt-5 text-left text-sm">
                <div className="flex items-center gap-2.5">
                  <dt>
                    <Mail className="size-4 text-muted" aria-label="Email" />
                  </dt>
                  <dd className="min-w-0 truncate text-fg">{me.email}</dd>
                </div>
                <div className="flex items-center gap-2.5">
                  <dt>
                    <Phone className="size-4 text-muted" aria-label="Số điện thoại" />
                  </dt>
                  <dd className="text-fg">{me.phone || <span className="text-muted">Chưa có</span>}</dd>
                </div>
              </dl>
            </CardBody>
          </Card>
          <ProfileForm key={JSON.stringify(me)} profile={me} />
        </div>
      )}
    </>
  )
}

/** Ảnh đại diện: gửi file lên PUT /users/me/avatar, server tải lên R2 rồi lưu link */
function AvatarUpload() {
  const queryClient = useQueryClient()
  const fileInput = useRef<HTMLInputElement>(null)
  const [error, setError] = useState<string | null>(null)
  const upload = useMutation({
    mutationFn: updateAvatar,
    onSuccess: (updated) => {
      queryClient.setQueryData(queryKeys.me, updated)
      toast.success('Đã cập nhật ảnh đại diện')
    },
    onError: (err) => setError(errorMessage(err)),
  })

  const onFile = (list: FileList | null) => {
    const files = Array.from(list ?? [])
    if (fileInput.current) fileInput.current.value = ''
    if (!files.length) return
    const invalid = imageFilesError(files, 1)
    setError(invalid)
    if (!invalid) upload.mutate(files[0])
  }

  return (
    <>
      <input ref={fileInput} type="file" accept={IMAGE_TYPES.join(',')} hidden onChange={(e) => onFile(e.target.files)} />
      <Button size="sm" className="mt-3" loading={upload.isPending} icon={<Camera />} onClick={() => fileInput.current?.click()}>
        Đổi ảnh đại diện
      </Button>
      {error && (
        <p className="mt-2 text-xs font-medium text-danger" role="alert">
          {error}
        </p>
      )}
    </>
  )
}

function ProfileForm({ profile }: { profile: Profile }) {
  const queryClient = useQueryClient()
  const [formError, setFormError] = useState<string | null>(null)
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting, isDirty },
  } = useForm<ProfileValues>({ resolver: zodResolver(profileSchema), defaultValues: toValues(profile) })

  const save = useMutation({ mutationFn: updateMe })

  const onSubmit = handleSubmit(async (v) => {
    setFormError(null)
    const original = toValues(profile)
    // chỉ gửi trường đã đổi; không gửi chuỗi rỗng: backend sẽ lưu "" vào cột phone (unique) và dễ báo trùng
    const input: UpdateProfileInput = {}
    if (v.username !== original.username) input.username = v.username
    if (v.email !== original.email) input.email = v.email
    if (v.phone && v.phone !== original.phone) input.phone = v.phone
    if (!Object.keys(input).length) {
      toast.info('Không có thay đổi nào để lưu')
      return
    }
    try {
      const updated = await save.mutateAsync(input)
      queryClient.setQueryData(queryKeys.me, updated)
      toast.success('Đã cập nhật hồ sơ')
    } catch (err) {
      setFormError(errorMessage(err))
    }
  })

  return (
    <Card>
      <CardHeader title="Chỉnh sửa thông tin" description="Email dùng để đăng nhập trang quản trị." />
      <CardBody>
        <form onSubmit={onSubmit} noValidate className="space-y-5">
          {formError && <Alert tone="danger">{formError}</Alert>}
          <div className="grid gap-5 md:grid-cols-2">
            <Field id="profile-username" label="Tên hiển thị" required error={errors.username?.message}>
              <Input autoComplete="nickname" {...register('username')} />
            </Field>
            <Field id="profile-email" label="Email" required error={errors.email?.message}>
              <Input type="email" autoComplete="email" {...register('email')} />
            </Field>
            <Field
              id="profile-phone"
              label="Số điện thoại"
              error={errors.phone?.message}
              hint="Định dạng quốc tế E.164, ví dụ +84901234567."
            >
              <Input type="tel" inputMode="tel" autoComplete="tel" placeholder="+84…" {...register('phone')} />
            </Field>
          </div>
          <p className="text-xs text-muted">
            Backend hiện không hỗ trợ xoá số điện thoại đã lưu: để trống ô sẽ giữ nguyên giá trị cũ.
          </p>
          <div className="flex flex-col-reverse gap-2 border-t border-line pt-5 sm:flex-row sm:justify-end">
            <Button onClick={() => reset(toValues(profile))} disabled={!isDirty || isSubmitting}>
              Hoàn tác
            </Button>
            <Button type="submit" variant="primary" loading={isSubmitting} disabled={!isDirty} icon={<Save />}>
              Lưu thay đổi
            </Button>
          </div>
        </form>
      </CardBody>
    </Card>
  )
}
