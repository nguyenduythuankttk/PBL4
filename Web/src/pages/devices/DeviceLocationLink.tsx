import { MapPin } from 'lucide-react'
import { buttonClasses } from '../../components/ui/buttonStyles'
import { mapsUrl } from '../../lib/format'

export function DeviceLocationLink({ latitude, longitude, name }: {
  latitude: number | null
  longitude: number | null
  name?: string
}) {
  if (latitude == null || longitude == null) return null
  return (
    <a
      href={mapsUrl(latitude, longitude)}
      target="_blank"
      rel="noopener noreferrer"
      className={buttonClasses('ghost', 'sm')}
      aria-label={name ? `Xem vị trí ${name} trên Google Maps (tab mới)` : 'Kiểm tra trên Google Maps (tab mới)'}
    >
      <MapPin aria-hidden />
      {name ? 'Xem bản đồ' : 'Kiểm tra trên Google Maps'}
    </a>
  )
}
