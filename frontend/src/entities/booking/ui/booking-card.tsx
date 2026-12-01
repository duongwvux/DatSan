import { CalendarClock, MapPin } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { formatDate, formatTime, formatVnd } from '@/shared/lib'
import type { Booking } from '../model/types'
import { BookingStatusBadge } from './booking-status-badge'

/** Thẻ đơn trong danh sách "Lịch đặt của tôi". */
export function BookingCard({ booking, to, footer }: { booking: Booking; to: string; footer?: ReactNode }) {
  return (
    <article className="rounded-md border bg-card transition-colors hover:border-foreground/30">
      <Link to={to} className="block space-y-2 p-4 focus-visible:outline-none">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div className="min-w-0">
            <p className="truncate font-semibold">{booking.place.venueName}</p>
            <p className="text-sm text-muted-foreground">
              {booking.place.courtName} · {booking.place.sportName}
            </p>
          </div>
          <BookingStatusBadge status={booking.status} />
        </div>
        <p className="flex items-center gap-2 text-sm">
          <CalendarClock className="size-4 text-muted-foreground" />
          {formatTime(booking.startAt)}–{formatTime(booking.endAt)}, {formatDate(booking.startAt)}
        </p>
        <p className="flex items-center gap-2 text-sm text-muted-foreground">
          <MapPin className="size-4" />
          <span className="truncate">{booking.place.venueAddress}</span>
        </p>
        <div className="flex items-center justify-between text-sm">
          <span className="text-muted-foreground tabular">Mã {booking.bookingCode}</span>
          <span className="font-semibold tabular">{formatVnd(booking.invoice.totalAmount)}</span>
        </div>
      </Link>
      {footer && <div className="border-t px-4 py-3">{footer}</div>}
    </article>
  )
}
