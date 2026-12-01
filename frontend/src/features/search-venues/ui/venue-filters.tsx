import { useQuery } from '@tanstack/react-query'
import { LocateFixed, Search, X } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { HANOI_DISTRICTS, type VenueSearchParams } from '@/entities/venue'
import { sportQueries } from '@/entities/sport'
import { cn } from '@/shared/lib'
import { Button, Input, Label, NativeSelect } from '@/shared/ui'
import { SORT_OPTIONS } from '../model/search-params'

const RATINGS = [
  { value: '', label: 'Bất kỳ' },
  { value: '3', label: 'Từ 3 sao' },
  { value: '4', label: 'Từ 4 sao' },
  { value: '4.5', label: 'Từ 4,5 sao' },
]

/** Bộ lọc Q21: môn, quận/huyện, khoảng giá, số sao, sắp xếp (có "gần tôi" khi cho phép vị trí). */
export function VenueFilters({
  value,
  onChange,
  className,
}: {
  value: VenueSearchParams
  onChange: (next: VenueSearchParams) => void
  className?: string
}) {
  const { data: sports } = useQuery(sportQueries.list())
  const [q, setQ] = useState(value.q ?? '')
  const [minPrice, setMinPrice] = useState(value.minPrice ? String(value.minPrice / 1000) : '')
  const [maxPrice, setMaxPrice] = useState(value.maxPrice ? String(value.maxPrice / 1000) : '')
  const [locating, setLocating] = useState(false)

  // Đồng bộ ô nhập khi URL đổi từ bên ngoài (quay lại trang, xóa bộ lọc) — so với giá trị lần trước.
  const [synced, setSynced] = useState({ q: value.q, minPrice: value.minPrice, maxPrice: value.maxPrice })
  if (synced.q !== value.q || synced.minPrice !== value.minPrice || synced.maxPrice !== value.maxPrice) {
    setSynced({ q: value.q, minPrice: value.minPrice, maxPrice: value.maxPrice })
    setQ(value.q ?? '')
    setMinPrice(value.minPrice ? String(value.minPrice / 1000) : '')
    setMaxPrice(value.maxPrice ? String(value.maxPrice / 1000) : '')
  }

  const update = (patch: Partial<VenueSearchParams>) => onChange({ ...value, ...patch, page: 0 })
  const price = (text: string) =>
    text.trim() && Number(text) >= 0 ? Math.round(Number(text) * 1000) : undefined
  const hasLocation = value.lat !== undefined && value.lng !== undefined

  const locate = () => {
    if (!('geolocation' in navigator)) {
      toast.error('Trình duyệt không hỗ trợ lấy vị trí.')
      return
    }
    setLocating(true)
    navigator.geolocation.getCurrentPosition(
      (position) => {
        setLocating(false)
        update({
          lat: Math.round(position.coords.latitude * 1e5) / 1e5,
          lng: Math.round(position.coords.longitude * 1e5) / 1e5,
          sort: 'distance,asc',
        })
      },
      () => {
        setLocating(false)
        toast.error('Không lấy được vị trí. Hãy cho phép truy cập vị trí rồi thử lại.')
      },
      { timeout: 10_000 },
    )
  }

  return (
    <div className={cn('space-y-4', className)}>
      <form
        className="flex gap-2"
        onSubmit={(event) => {
          event.preventDefault()
          update({ q: q.trim() || undefined })
        }}
      >
        <label className="relative flex-1">
          <span className="sr-only">Tên sân hoặc địa chỉ</span>
          <Search className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input
            value={q}
            onChange={(event) => setQ(event.target.value)}
            placeholder="Tên sân, đường…"
            className="pl-9"
          />
        </label>
        <Button type="submit">Tìm</Button>
      </form>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-1">
        <div className="space-y-2">
          <Label htmlFor="filter-sport">Môn thể thao</Label>
          <NativeSelect
            id="filter-sport"
            value={value.sportId ?? ''}
            onChange={(event) => update({ sportId: event.target.value || undefined })}
          >
            <option value="">Tất cả môn</option>
            {sports?.map((sport) => (
              <option key={sport.id} value={sport.id}>
                {sport.name}
              </option>
            ))}
          </NativeSelect>
        </div>

        <div className="space-y-2">
          <Label htmlFor="filter-district">Quận / huyện</Label>
          <NativeSelect
            id="filter-district"
            value={value.district ?? ''}
            onChange={(event) => update({ district: event.target.value || undefined })}
          >
            <option value="">Toàn Hà Nội</option>
            {HANOI_DISTRICTS.map((district) => (
              <option key={district} value={district}>
                {district}
              </option>
            ))}
          </NativeSelect>
        </div>

        <fieldset className="space-y-2">
          <legend className="text-sm font-medium">Giá mỗi giờ (nghìn đồng)</legend>
          <form
            className="flex items-center gap-2"
            onSubmit={(event) => {
              event.preventDefault()
              update({ minPrice: price(minPrice), maxPrice: price(maxPrice) })
            }}
            onBlur={() => {
              if (price(minPrice) !== value.minPrice || price(maxPrice) !== value.maxPrice)
                update({ minPrice: price(minPrice), maxPrice: price(maxPrice) })
            }}
          >
            <Input
              inputMode="numeric"
              aria-label="Giá thấp nhất (nghìn đồng)"
              placeholder="Từ"
              value={minPrice}
              onChange={(event) => setMinPrice(event.target.value.replace(/\D/g, ''))}
            />
            <span aria-hidden>–</span>
            <Input
              inputMode="numeric"
              aria-label="Giá cao nhất (nghìn đồng)"
              placeholder="Đến"
              value={maxPrice}
              onChange={(event) => setMaxPrice(event.target.value.replace(/\D/g, ''))}
            />
            <button type="submit" className="sr-only">
              Áp dụng khoảng giá
            </button>
          </form>
        </fieldset>

        <div className="space-y-2">
          <Label htmlFor="filter-rating">Đánh giá</Label>
          <NativeSelect
            id="filter-rating"
            value={value.minRating !== undefined ? String(value.minRating) : ''}
            onChange={(event) =>
              update({ minRating: event.target.value ? Number(event.target.value) : undefined })
            }
          >
            {RATINGS.map((rating) => (
              <option key={rating.value} value={rating.value}>
                {rating.label}
              </option>
            ))}
          </NativeSelect>
        </div>

        <div className="space-y-2">
          <Label htmlFor="filter-sort">Sắp xếp</Label>
          <NativeSelect
            id="filter-sort"
            value={value.sort ?? 'ratingAverage,desc'}
            onChange={(event) => {
              const sort = event.target.value as VenueSearchParams['sort']
              if (sort === 'distance,asc' && !hasLocation) locate()
              else update({ sort })
            }}
          >
            {SORT_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </NativeSelect>
        </div>
      </div>

      <div className="flex flex-wrap gap-2">
        <Button type="button" variant="outline" size="sm" onClick={locate} disabled={locating}>
          <LocateFixed />
          {locating ? 'Đang lấy vị trí…' : hasLocation ? 'Cập nhật vị trí' : 'Sân gần tôi'}
        </Button>
        <Button
          type="button"
          variant="ghost"
          size="sm"
          onClick={() => onChange({ page: 0, size: value.size })}
        >
          <X />
          Xóa bộ lọc
        </Button>
      </div>
    </div>
  )
}
