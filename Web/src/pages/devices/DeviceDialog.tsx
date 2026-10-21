import { zodResolver } from '@hookform/resolvers/zod'
import { useQueryClient } from '@tanstack/react-query'
import { Check, Copy, LocateFixed, Save } from 'lucide-react'
import { useState } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { toast } from 'sonner'
import { createDevice, updateDevice, type CreatedDevice, type Device } from '../../api/devices'
import { errorMessage } from '../../api/errors'
import { queryKeys } from '../../api/queryKeys'
import { Button } from '../../components/ui/Button'
import { Alert } from '../../components/ui/Feedback'
import { Field, Input } from '../../components/ui/Field'
import { Modal } from '../../components/ui/Modal'
import { DeviceLocationLink } from './DeviceLocationLink'
import { deviceSchema, deviceToValues, toDeviceInput, type DeviceFormValues } from './deviceSchema'

export function DeviceDialog({ device, onClose }: { device?: Device; onClose(): void }) {
  const queryClient = useQueryClient()
  const [created, setCreated] = useState<CreatedDevice | null>(null)
  const [formError, setFormError] = useState<string | null>(null)
  const [locationError, setLocationError] = useState<string | null>(null)
  const [locating, setLocating] = useState(false)
  const [copied, setCopied] = useState(false)
  const { register, control, handleSubmit, setValue, formState: { errors, isSubmitting, isDirty } } = useForm<DeviceFormValues>({
    resolver: zodResolver(deviceSchema),
    defaultValues: deviceToValues(device),
  })
  const [lat, lng] = useWatch({ control, name: ['latitude', 'longitude'] })
  const coordsValid = deviceSchema.shape.latitude.safeParse(lat).success && deviceSchema.shape.longitude.safeParse(lng).success

  const submit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      const input = toDeviceInput(values)
      if (device) {
        await updateDevice(device.device_id, input)
        toast.success('Đã cập nhật thiết bị và vị trí')
        onClose()
      } else {
        // Key chỉ giữ trong hộp thoại này, không đưa vào cache hay localStorage.
        setCreated(await createDevice(input))
      }
      void queryClient.invalidateQueries({ queryKey: queryKeys.allDevices })
    } catch (error) {
      setFormError(errorMessage(error))
    }
  })

  const fillLocation = () => {
    setLocationError(null)
    if (!navigator.geolocation) {
      setLocationError('Trình duyệt không hỗ trợ lấy vị trí. Hãy nhập tọa độ thủ công.')
      return
    }
    setLocating(true)
    navigator.geolocation.getCurrentPosition(
      ({ coords }) => {
        setValue('latitude', coords.latitude.toFixed(6), { shouldValidate: true, shouldDirty: true })
        setValue('longitude', coords.longitude.toFixed(6), { shouldValidate: true, shouldDirty: true })
        setLocating(false)
      },
      (error) => {
        setLocationError(error.code === error.PERMISSION_DENIED
          ? 'Bạn chưa cho phép truy cập vị trí. Hãy cấp quyền hoặc nhập tọa độ thủ công.'
          : 'Không lấy được vị trí hiện tại. Hãy thử lại hoặc nhập tọa độ thủ công.')
        setLocating(false)
      },
      { enableHighAccuracy: true, timeout: 10_000 },
    )
  }

  const copyKey = async () => {
    if (!created) return
    try {
      await navigator.clipboard.writeText(created.device_key)
      setCopied(true)
      setFormError(null)
    } catch {
      setFormError('Không sao chép tự động được. Bạn có thể chọn và sao chép khóa bên dưới.')
    }
  }

  return (
    <Modal
      open
      title={created ? 'Đã thêm thiết bị ESP' : device ? 'Cập nhật thiết bị ESP' : 'Thêm thiết bị ESP'}
      description={created ? `${created.name} · #${created.device_id}` : 'Đặt tên dễ nhận biết và khai báo vị trí lắp đặt của thiết bị.'}
      onClose={onClose}
      dismissible={!isSubmitting && !locating && !created}
      footer={created ? (
        <Button variant="primary" onClick={onClose}>Đã lưu khóa, hoàn tất</Button>
      ) : (
        <>
          <Button onClick={onClose} disabled={isSubmitting || locating}>Huỷ</Button>
          <Button type="submit" form="device-form" variant="primary" loading={isSubmitting} disabled={locating || (!!device && !isDirty)} icon={<Save aria-hidden />}>
            {device ? 'Lưu thay đổi' : 'Thêm thiết bị'}
          </Button>
        </>
      )}
    >
      {created ? (
        <div className="space-y-4 pb-2">
          <Alert tone="success" title="Thiết bị đã được đăng ký">
            Lưu khóa kết nối trước khi đóng. Khóa chỉ hiển thị một lần và dùng để cấu hình ESP gửi ảnh.
          </Alert>
          {formError && <Alert tone="danger">{formError}</Alert>}
          <Field id="device-key" label="Khóa kết nối (device key)" hint="Giữ khóa riêng tư; ESP gửi khóa trong header X-Device-Key.">
            <Input readOnly value={created.device_key} className="font-mono" onFocus={(event) => event.target.select()} />
          </Field>
          <div className="flex flex-wrap gap-2">
            <Button onClick={copyKey} icon={copied ? <Check aria-hidden /> : <Copy aria-hidden />}>
              {copied ? 'Đã sao chép' : 'Sao chép khóa'}
            </Button>
            <DeviceLocationLink latitude={created.latitude} longitude={created.longitude} name={created.name} />
          </div>
        </div>
      ) : (
        <form id="device-form" onSubmit={submit} noValidate className="space-y-5 pb-2">
          {formError && <Alert tone="danger">{formError}</Alert>}
          <fieldset disabled={isSubmitting || locating} className="min-w-0 space-y-5">
            <Field id="device-name" label="Tên thiết bị" required error={errors.name?.message}>
              <Input autoFocus maxLength={100} placeholder="ESP32-CAM · Cổng chính" {...register('name')} />
            </Field>
            <div className="grid gap-5 sm:grid-cols-2">
              <Field id="device-latitude" label="Vĩ độ (latitude)" required hint="Từ -90 đến 90." error={errors.latitude?.message}>
                <Input inputMode="decimal" placeholder="16.054407" {...register('latitude')} />
              </Field>
              <Field id="device-longitude" label="Kinh độ (longitude)" required hint="Từ -180 đến 180." error={errors.longitude?.message}>
                <Input inputMode="decimal" placeholder="108.202167" {...register('longitude')} />
              </Field>
            </div>
          </fieldset>
          <div className="space-y-3">
            <p className="text-sm leading-relaxed text-muted">Đây là vị trí lắp đặt đã khai báo, không tự cập nhật khi ESP di chuyển. Chỉ dùng vị trí hiện tại khi bạn đang ở cạnh thiết bị.</p>
            <div className="flex flex-wrap gap-2">
              <Button size="sm" onClick={fillLocation} loading={locating} disabled={isSubmitting} icon={<LocateFixed aria-hidden />}>Dùng vị trí hiện tại</Button>
              {coordsValid && <DeviceLocationLink latitude={Number(lat)} longitude={Number(lng)} />}
            </div>
            {locationError && <Alert tone="danger">{locationError}</Alert>}
          </div>
        </form>
      )}
    </Modal>
  )
}
