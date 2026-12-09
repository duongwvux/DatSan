import { AlertTriangle, Phone } from 'lucide-react'
import { BOOKING_TYPE_LABEL, BookingStatusBadge, type OwnerBooking } from '@/entities/booking'
import { OwnerBookingActions } from '@/features/owner-booking-actions'
import {
  formatDate,
  formatDateTime,
  formatDurationLong,
  formatTime,
  formatVnd,
  useCountdown,
} from '@/shared/lib'
import { Badge, DetailList } from '@/shared/ui'

/** Một đơn trong danh sách chủ sân: nổi bật đơn chờ duyệt với hạn duyệt đếm ngược, cờ quá hạn chốt kết quả. */
export function OwnerBookingRow({
  booking,
  expanded = false,
}: {
  booking: OwnerBooking
  expanded?: boolean
}) {
  const approvalLeft = useCountdown(booking.status === 'PAID' ? booking.approvalDeadline : null)
  const ended = useCountdown(booking.status === 'CONFIRMED' ? booking.endAt : null) === 0
  const person = booking.member ?? booking.guest
  const pending = booking.status === 'PAID'

  return (
    <article
      className={
        pending ? 'rounded-md border-2 border-court-blue/50 bg-card p-4' : 'rounded-md border bg-card p-4'
      }
    >
      <div className="flex flex-col gap-3 lg:flex-row lg:items-start">
        <div className="min-w-0 flex-1 space-y-1.5">
          <div className="flex flex-wrap items-center gap-2">
            <BookingStatusBadge status={booking.status} />
            <Badge variant="outline">{BOOKING_TYPE_LABEL[booking.bookingType]}</Badge>
            {booking.resultOverdue && (
              <Badge variant="outline" className="border-destructive/30 bg-destructive/10 text-destructive">
                <AlertTriangle /> Quá hạn chốt kết quả
              </Badge>
            )}
            <span className="text-sm text-muted-foreground tabular">{booking.bookingCode}</span>
          </div>
          <p className="font-medium">
            {booking.place.courtName} · {formatTime(booking.startAt)}–{formatTime(booking.endAt)},{' '}
            {formatDate(booking.startAt)}
          </p>
          <p className="flex flex-wrap items-center gap-x-3 text-sm text-muted-foreground">
            <span>
              {person?.fullName}
              {booking.member?.accountCode && ` · ${booking.member.accountCode}`}
            </span>
            {person?.phone && (
              <a href={`tel:${person.phone}`} className="inline-flex items-center gap-1 hover:underline">
                <Phone className="size-3.5" /> {person.phone}
              </a>
            )}
            <span>
              {formatVnd(booking.invoice.totalAmount)}
              {booking.bookingType === 'OWNER_GUEST_BOOKING' &&
                ` · đã thu ${formatVnd(booking.actualReceived)}`}
            </span>
          </p>
          {pending && booking.approvalDeadline && (
            <p
              className={
                approvalLeft < 3600
                  ? 'text-sm font-medium text-destructive'
                  : 'text-sm font-medium text-court-blue'
              }
            >
              {approvalLeft > 0
                ? `Hạn duyệt còn ${formatDurationLong(approvalLeft)} (trước ${formatDateTime(booking.approvalDeadline)})`
                : 'Đã quá hạn duyệt — đơn sẽ tự hủy'}
            </p>
          )}
          {booking.status === 'CONFIRMED' && !booking.resultOverdue && ended && (
            <p className="text-sm text-muted-foreground">
              Chốt kết quả trước {formatDateTime(booking.resultDeadline)}
            </p>
          )}
          {expanded && (
            <DetailList
              className="pt-2"
              items={[
                ['Tạo lúc', formatDateTime(booking.createdAt)],
                ...(booking.paidAt
                  ? [['Thanh toán', formatDateTime(booking.paidAt)] as [string, string]]
                  : []),
                ...(booking.guest
                  ? [['Ngày sinh khách', formatDate(booking.guest.dateOfBirth)] as [string, string]]
                  : []),
                ...(booking.note ? [['Ghi chú', booking.note] as [string, string]] : []),
                ...(booking.cancelReason ? [['Lý do hủy', booking.cancelReason] as [string, string]] : []),
              ]}
            />
          )}
        </div>
        <OwnerBookingActions booking={booking} />
      </div>
    </article>
  )
}
