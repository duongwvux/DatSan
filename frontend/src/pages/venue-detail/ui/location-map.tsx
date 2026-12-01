import type { VenueDetail } from '@/entities/venue'
import { MapView } from '@/shared/map'

/** Bản đồ vị trí một sân — tách file để lazy-load Leaflet. */
export default function LocationMap({ venue }: { venue: VenueDetail }) {
  if (!venue.location) return null
  return (
    <MapView
      className="h-60"
      markers={[{ id: venue.id, position: venue.location, label: venue.name, active: true }]}
    />
  )
}
