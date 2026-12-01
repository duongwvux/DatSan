import { useQuery } from '@tanstack/react-query'
import { MapPin } from 'lucide-react'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { sportQueries } from '@/entities/sport'
import { routes } from '@/shared/config'
import { cn } from '@/shared/lib'
import { Button, Input, Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/shared/ui'
import { toSearchString } from '../model/search-params'

const ALL = 'ALL'

type VenueSearchBarProps = {
  className?: string
  /** `row`: một hàng ngang. `stack`: xếp dọc trong cột hẹp (hero trang chủ). */
  layout?: 'row' | 'stack'
}

/** Thanh tìm kiếm nhanh: từ khóa + môn, điều hướng sang trang kết quả. Không lọc theo ngày/giờ trống (Q09). */
export function VenueSearchBar({ className, layout = 'row' }: VenueSearchBarProps) {
  const navigate = useNavigate()
  const { data: sports } = useQuery(sportQueries.list())
  const [q, setQ] = useState('')
  const [sportId, setSportId] = useState(ALL)

  const handleSubmit = (event: FormEvent) => {
    event.preventDefault()
    navigate({
      pathname: routes.venues,
      search: toSearchString({ q: q.trim() || undefined, sportId: sportId === ALL ? undefined : sportId }),
    })
  }

  const stacked = layout === 'stack'
  const field = 'h-12 rounded-md border-0 bg-card shadow-none focus-visible:ring-2 focus-visible:ring-ring'

  return (
    <form
      onSubmit={handleSubmit}
      className={cn('grid gap-2', stacked ? 'grid-cols-2' : 'md:grid-cols-[1.6fr_1fr_auto]', className)}
    >
      <label className={cn('relative', stacked && 'col-span-2')}>
        <span className="sr-only">Tên sân hoặc khu vực</span>
        <MapPin className="absolute top-1/2 left-3 size-5 -translate-y-1/2 text-muted-foreground" />
        <Input
          value={q}
          onChange={(event) => setQ(event.target.value)}
          placeholder="Tên sân, quận, đường…"
          className={cn(field, 'pl-10 text-base')}
        />
      </label>
      <Select value={sportId} onValueChange={setSportId}>
        <SelectTrigger className={cn(field, 'h-12! w-full text-base')} aria-label="Môn thể thao">
          <SelectValue />
        </SelectTrigger>
        <SelectContent>
          <SelectItem value={ALL}>Tất cả môn</SelectItem>
          {sports?.map((sport) => (
            <SelectItem key={sport.id} value={sport.id}>
              {sport.name}
            </SelectItem>
          ))}
        </SelectContent>
      </Select>
      <Button type="submit" size="lg" className="press h-12 px-7 text-base">
        Tìm sân
      </Button>
    </form>
  )
}
