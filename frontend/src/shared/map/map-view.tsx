import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { useEffect, type ReactNode } from 'react'
import { MapContainer, Marker, Popup, TileLayer, useMap, useMapEvents } from 'react-leaflet'
import { cn } from '@/shared/lib/cn'
import { HANOI_CENTER, type LatLng } from './geo'

/**
 * Bản đồ OpenStreetMap (react-leaflet). Segment riêng `shared/map` để chỉ những trang cần bản đồ
 * mới tải Leaflet — import qua `React.lazy` ở tầng trang/widget.
 */

export interface MapMarker {
  id: string
  position: LatLng
  label: string
  popup?: ReactNode
  active?: boolean
}

/** Marker dạng HTML dùng màu từ design tokens (tránh ảnh marker mặc định của Leaflet bị hỏng khi bundle). */
function pin(active?: boolean) {
  return L.divIcon({
    className: '',
    html: `<span class="${cn(
      'block size-5 -translate-x-1/2 -translate-y-full rotate-45 rounded-full rounded-br-none border-2 border-white shadow',
      active ? 'bg-ball' : 'bg-court-green',
    )}"></span>`,
    iconSize: [0, 0],
  })
}

function FitBounds({ markers }: { markers: MapMarker[] }) {
  const map = useMap()
  useEffect(() => {
    if (markers.length === 0) return
    if (markers.length === 1) {
      map.setView([markers[0]!.position.lat, markers[0]!.position.lng], 15)
      return
    }
    map.fitBounds(L.latLngBounds(markers.map((m) => [m.position.lat, m.position.lng] as [number, number])), {
      padding: [32, 32],
    })
  }, [map, markers])
  return null
}

export function MapView({
  markers,
  className,
  center = HANOI_CENTER,
  zoom = 12,
  fit = true,
}: {
  markers: MapMarker[]
  className?: string
  center?: LatLng
  zoom?: number
  fit?: boolean
}) {
  return (
    <MapContainer
      center={[center.lat, center.lng]}
      zoom={zoom}
      scrollWheelZoom={false}
      className={cn('z-0 h-80 w-full rounded-md', className)}
    >
      <TileLayer
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
      />
      {fit && <FitBounds markers={markers} />}
      {markers.map((marker) => (
        <Marker
          key={marker.id}
          position={[marker.position.lat, marker.position.lng]}
          icon={pin(marker.active)}
          title={marker.label}
          alt={marker.label}
        >
          {marker.popup && <Popup>{marker.popup}</Popup>}
        </Marker>
      ))}
    </MapContainer>
  )
}

function ClickHandler({ onPick }: { onPick: (point: LatLng) => void }) {
  useMapEvents({
    click: (event) =>
      onPick({ lat: Number(event.latlng.lat.toFixed(6)), lng: Number(event.latlng.lng.toFixed(6)) }),
  })
  return null
}

/** Chọn tọa độ bằng cách bấm lên bản đồ. */
export function LocationPicker({
  value,
  onChange,
  className,
}: {
  value: LatLng | null
  onChange: (point: LatLng) => void
  className?: string
}) {
  const center = value ?? HANOI_CENTER
  return (
    <MapContainer
      center={[center.lat, center.lng]}
      zoom={value ? 16 : 12}
      scrollWheelZoom={false}
      className={cn('z-0 h-72 w-full cursor-crosshair rounded-md', className)}
    >
      <TileLayer
        attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>'
        url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"
      />
      <ClickHandler onPick={onChange} />
      {value && <Marker position={[value.lat, value.lng]} icon={pin(true)} />}
    </MapContainer>
  )
}
