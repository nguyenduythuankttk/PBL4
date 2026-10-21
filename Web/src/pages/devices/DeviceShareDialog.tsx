import { useMutation } from '@tanstack/react-query'
import { QrCode } from 'lucide-react'
import QRCode from 'qrcode'
import { shareDevice, type Device } from '../../api/devices'
import { errorMessage } from '../../api/errors'
import { Button } from '../../components/ui/Button'
import { Alert } from '../../components/ui/Feedback'
import { Modal } from '../../components/ui/Modal'
import { formatDateTime } from '../../lib/format'

/** Tạo QR để người khác quét bằng app mobile và xem ảnh thiết bị này chụp. Bấm tạo (không tự gọi khi mở) vì mỗi lần tạo làm mã cũ hết hiệu lực. */
export function DeviceShareDialog({ device, onClose }: { device: Device; onClose(): void }) {
  const share = useMutation({
    mutationFn: async () => {
      const res = await shareDevice(device.device_id)
      return { ...res, image: await QRCode.toDataURL(res.qr_content, { width: 320, margin: 2 }) }
    },
  })

  return (
    <Modal
      open
      title="Chia sẻ thiết bị ESP"
      description={`${device.name} · #${device.device_id}`}
      onClose={onClose}
      dismissible={!share.isPending}
      footer={(
        <>
          <Button onClick={onClose} disabled={share.isPending}>Đóng</Button>
          <Button variant="primary" onClick={() => share.mutate()} loading={share.isPending} icon={<QrCode aria-hidden />}>
            {share.data ? 'Tạo mã mới' : 'Tạo mã QR'}
          </Button>
        </>
      )}
    >
      <div className="space-y-4 pb-2">
        {share.error && <Alert tone="danger">{errorMessage(share.error)}</Alert>}
        {share.data && (
          <div className="flex flex-col items-center gap-3">
            <img src={share.data.image} alt={`Mã QR chia sẻ ${device.name}`} className="size-64 rounded-2xl border border-line bg-white" />
            <p className="text-sm text-muted" aria-live="polite">Hết hạn lúc {formatDateTime(share.data.expires_at)}</p>
          </div>
        )}
        <p className="text-sm leading-relaxed text-muted">
          Người dùng mở app mobile, bấm nút quét QR giữa thanh điều hướng rồi quét mã này để xem món thiết bị chụp và nhận diện (chỉ ảnh chụp sau khi tham gia).
          Mã dùng được cho nhiều người trong 10 phút; tạo mã mới thì mã cũ hết hiệu lực.
        </p>
      </div>
    </Modal>
  )
}
