import type { VenueSearchParams, VenueSort } from '@/entities/venue'

/** Bộ lọc tìm sân (Q21) ↔ URL query — để chia sẻ link và giữ bộ lọc khi quay lại. */

export const SORT_OPTIONS: Array<{ value: VenueSort; label: string; needsLocation?: boolean }> = [
  { value: 'ratingAverage,desc', label: 'Đánh giá cao nhất' },
  { value: 'minPricePerHour,asc', label: 'Giá thấp đến cao' },
  { value: 'minPricePerHour,desc', label: 'Giá cao đến thấp' },
  { value: 'distance,asc', label: 'Gần tôi nhất', needsLocation: true },
]

export const PAGE_SIZE = 12

const SORTS = SORT_OPTIONS.map((option) => option.value)

function toNumber(value: string | null) {
  if (value === null || value.trim() === '') return undefined
  const parsed = Number(value)
  return Number.isFinite(parsed) ? parsed : undefined
}

export function parseVenueSearch(search: URLSearchParams): VenueSearchParams {
  const sort = search.get('sort') as VenueSort | null
  const lat = toNumber(search.get('lat'))
  const lng = toNumber(search.get('lng'))
  return {
    q: search.get('q')?.trim() || undefined,
    sportId: search.get('sportId') || undefined,
    district: search.get('district') || undefined,
    minPrice: toNumber(search.get('minPrice')),
    maxPrice: toNumber(search.get('maxPrice')),
    minRating: toNumber(search.get('minRating')),
    featured: search.get('featured') === 'true' || undefined,
    sort:
      sort && SORTS.includes(sort) && (sort !== 'distance,asc' || (lat !== undefined && lng !== undefined))
        ? sort
        : undefined,
    lat,
    lng,
    page: Math.max(0, toNumber(search.get('page')) ?? 0),
    size: PAGE_SIZE,
  }
}

export function toSearchString(params: VenueSearchParams) {
  const search = new URLSearchParams()
  const entries: Array<[string, unknown]> = [
    ['q', params.q],
    ['sportId', params.sportId],
    ['district', params.district],
    ['minPrice', params.minPrice],
    ['maxPrice', params.maxPrice],
    ['minRating', params.minRating],
    ['featured', params.featured ? 'true' : undefined],
    ['sort', params.sort],
    ['lat', params.lat],
    ['lng', params.lng],
    ['page', params.page ? params.page : undefined],
  ]
  for (const [key, value] of entries) {
    if (value !== undefined && value !== null && value !== '') search.set(key, String(value))
  }
  return search.toString()
}

/** Đếm số bộ lọc đang bật (hiện trên nút "Bộ lọc" ở điện thoại). */
export function activeFilterCount(params: VenueSearchParams) {
  return [params.sportId, params.district, params.minPrice, params.maxPrice, params.minRating].filter(
    (value) => value !== undefined,
  ).length
}
