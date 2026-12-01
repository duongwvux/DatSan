export interface LatLng {
  lat: number
  lng: number
}

/** Hà Nội — tâm mặc định. */
export const HANOI_CENTER: LatLng = { lat: 21.0278, lng: 105.8342 }

/** Link "Chỉ đường" mở Google Maps. */
export function directionsUrl(point: LatLng) {
  return `https://www.google.com/maps/dir/?api=1&destination=${point.lat},${point.lng}`
}
