import { useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, LayoutGrid } from 'lucide-react'
import { Link } from 'react-router'
import { BookingStatusBadge, bookingQueries, type OwnerBooking } from '@/entities/booking'
import { courtQueries } from '@/entities/court'
import { statisticsQueries } from '@/entities/revenue'
import { OwnerBookingActions } from '@/features/owner-booking-actions'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { routes } from '@/shared/config'
import { useTopic } from '@/shared/realtime'
import { dayjs, formatDate, formatDurationLong, formatTime, formatVnd, useCountdown } from '@/shared/lib'
import { Button, EmptyState, PageHeader, Skeleton, StatTile } from '@/shared/ui'

function PendingRow({ booking }: { booking: OwnerBooking }) {
  const left = useCountdown(booking.approvalDeadline)
  return (
    <li className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center">
      <div className="min-w-0 flex-1">
        <p className="font-medium">
          {booking.place.courtName} · {formatTime(booking.startAt)}–{formatTime(booking.endAt)},{' '}
          {formatDate(booking.startAt)}
        </p>
        <p className="text-sm text-muted-foreground">
          {booking.member?.fullName} · {formatVnd(booking.invoice.totalAmount)} ·{' '}
          <span className={left < 3600 ? 'font-medium text-destructive' : ''}>
            {left > 0 ? `còn ${formatDurationLong(left)} để duyệt` : 'đã quá hạn duyệt'}
          </span>
        </p>
      </div>
      <OwnerBookingActions booking={booking} />
    </li>
  )
}

/** Trang tổng quan chủ sân: số liệu 30 ngày, đơn chờ duyệt, đơn cần chốt kết quả. */
export function OwnerOverviewPage() {
  const queryClient = useQueryClient()
  const today = dayjs().format('YYYY-MM-DD')
  const stats = useQuery(
    statisticsQueries.owner({
      from: dayjs().subtract(29, 'day').format('YYYY-MM-DD'),
      to: today,
      granularity: 'DAY',
    }),
  )
  const pending = useQuery(bookingQueries.ownerList({ status: 'PAID', size: 20 }))
  const confirmed = useQuery(bookingQueries.ownerList({ status: 'CONFIRMED', to: today, size: 50 }))
  const courts = useQuery(courtQueries.ownerList())
  const refresh = () => void queryClient.invalidateQueries({ queryKey: bookingQueries.ownerAll() })
  useTopic('/user/queue/owner-bookings', refresh, refresh)

  const needResult = (confirmed.data?.items ?? []).filter((booking) => dayjs().isAfter(booking.endAt))

  return (
    <OwnerVenueGuard>
      {(venue) => (
        <div className="space-y-8">
          <PageHeader title={venue.name} description="Tổng quan 30 ngày qua" />

          {courts.data && courts.data.length === 0 && (
            <EmptyState
              icon={LayoutGrid}
              title="Địa điểm chưa có sân con"
              description="Thêm sân con, giờ mở cửa và bảng giá để khách bắt đầu đặt được."
              action={
                <Button asChild>
                  <Link to={routes.owner.courts}>Thêm sân con</Link>
                </Button>
              }
            />
          )}

          {stats.isPending ? (
            <Skeleton className="h-28 w-full" />
          ) : stats.data ? (
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <StatTile label="Tiền thực nhận" value={formatVnd(stats.data.actualReceived)} />
              <StatTile label="Hoa hồng phải nộp" value={formatVnd(stats.data.commissionDue)} />
              <StatTile label="Tỷ lệ lấp đầy" value={`${Math.round(stats.data.occupancyRate * 100)}%`} />
              <StatTile label="Đơn chờ duyệt" value={stats.data.pendingApprovalCount} />
            </div>
          ) : null}

          <section className="space-y-3" aria-labelledby="pending-title">
            <div className="flex items-center justify-between">
              <h2 id="pending-title" className="text-xl font-semibold">
                Đơn chờ duyệt
              </h2>
              <Button asChild variant="link">
                <Link to={`${routes.owner.bookings}?status=PAID`}>Tất cả đơn</Link>
              </Button>
            </div>
            {pending.isPending ? (
              <Skeleton className="h-20 w-full" />
            ) : !pending.data?.items.length ? (
              <p className="text-sm text-muted-foreground">Không có đơn nào đang chờ duyệt.</p>
            ) : (
              <ul className="space-y-2">
                {pending.data.items.map((booking) => (
                  <PendingRow key={booking.id} booking={booking} />
                ))}
              </ul>
            )}
          </section>

          {needResult.length > 0 && (
            <section className="space-y-3" aria-labelledby="result-title">
              <h2 id="result-title" className="text-xl font-semibold">
                Cần chốt kết quả
              </h2>
              <ul className="space-y-2">
                {needResult.map((booking) => (
                  <li
                    key={booking.id}
                    className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center"
                  >
                    <div className="min-w-0 flex-1">
                      <p className="flex flex-wrap items-center gap-2 font-medium">
                        {booking.place.courtName} · {formatTime(booking.startAt)}–{formatTime(booking.endAt)},{' '}
                        {formatDate(booking.startAt)}
                        <BookingStatusBadge status={booking.status} />
                      </p>
                      <p className="text-sm text-muted-foreground">
                        {booking.member?.fullName ?? booking.guest?.fullName}
                        {booking.resultOverdue && (
                          <span className="ml-2 inline-flex items-center gap-1 text-destructive">
                            <AlertTriangle className="size-3.5" /> Quá hạn chốt kết quả
                          </span>
                        )}
                      </p>
                    </div>
                    <OwnerBookingActions booking={booking} />
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>
      )}
    </OwnerVenueGuard>
  )
}
