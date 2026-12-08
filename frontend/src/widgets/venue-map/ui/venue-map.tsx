import { Navigation, Star } from 'lucide-react'
import { Link } from 'react-router'
import type { VenueSummary } from '@/entities/venue'
import { routes } from '@/shared/config'
import { formatVndShort } from '@/shared/lib'
import { MapView, directionsUrl } from '@/shared/map'

/** Bản đồ các sân (UC-01): marker từng sân, bấm xem tóm tắt + link chi tiết + chỉ đường. */
export function VenueMap({ venues, className }: { venues: VenueSummary[]; className?: string }) {
  const markers = venues
    .filter((venue) => venue.location)
    .map((venue) => ({
      id: venue.id,
      position: venue.location!,
      label: venue.name,
      popup: (
        <div className="w-56 space-y-1.5 font-sans">
          {venue.coverImageUrl && (
            <img src={venue.coverImageUrl} alt="" className="aspect-[16/9] w-full rounded object-cover" />
          )}
          <p className="text-sm font-semibold">{venue.name}</p>
          <p className="text-xs text-muted-foreground">{venue.address}</p>
          <p className="flex items-center gap-2 text-xs">
            {venue.ratingAverage !== null && (
              <span className="inline-flex items-center gap-0.5">
                <Star className="size-3 fill-current" />
                {venue.ratingAverage.toFixed(1)}
              </span>
            )}
            {venue.minPricePerHour > 0 && <span>Từ {formatVndShort(venue.minPricePerHour)}/giờ</span>}
          </p>
          <div className="flex gap-3 pt-1 text-xs font-medium">
            <Link to={routes.venueDetail(venue.id)} className="underline underline-offset-2">
              Xem chi tiết
            </Link>
            <a
              href={directionsUrl(venue.location!)}
              target="_blank"
              rel="noreferrer"
              className="inline-flex items-center gap-1 underline underline-offset-2"
            >
              <Navigation className="size-3" />
              Chỉ đường
            </a>
          </div>
        </div>
      ),
    }))

  return <MapView markers={markers} className={className} />
}
