import { useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useState } from 'react'
import { BOOKING_STATUS_VIEW, bookingQueries, type OwnerBooking } from '@/entities/booking'
import { courtQueries } from '@/entities/court'
import { OwnerBookingRow } from '@/widgets/owner-booking-row'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { useTopic } from '@/shared/realtime'
import { businessDate, cn, dayjs, formatTime } from '@/shared/lib'
import {
  Button,
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  EmptyState,
  ErrorState,
  PageHeader,
  Skeleton,
} from '@/shared/ui'

const SHOWN = ['HOLD', 'PAYMENT_GRACE', 'PAID', 'CONFIRMED', 'COMPLETED', 'NO_SHOW']

/** UC-12 — lịch tuần: tất cả sân con trên một màn hình, bấm vào đơn để xem chi tiết và thao tác; cập nhật realtime. */
export function OwnerSchedulePage() {
  const queryClient = useQueryClient()
  const [weekStart, setWeekStart] = useState(() => {
    const today = dayjs()
    return today.subtract((today.day() + 6) % 7, 'day').startOf('day')
  })
  const [openBooking, setOpenBooking] = useState<OwnerBooking | null>(null)
  const days = Array.from({ length: 7 }, (_, index) => weekStart.add(index, 'day'))
  const from = days[0]!.format('YYYY-MM-DD')
  const to = days[6]!.format('YYYY-MM-DD')

  const courts = useQuery(courtQueries.ownerList())
  const bookings = useQuery(bookingQueries.ownerList({ from, to, size: 100 }))
  const blocks = useQueries({ queries: (courts.data ?? []).map((court) => courtQueries.blocks(court.id)) })
  const refresh = () => void queryClient.invalidateQueries({ queryKey: bookingQueries.ownerAll() })
  useTopic('/user/queue/owner-bookings', refresh, refresh)

  const items = (bookings.data?.items ?? []).filter((booking) => SHOWN.includes(booking.status))
  const current =
    openBooking && (bookings.data?.items.find((item) => item.id === openBooking.id) ?? openBooking)

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="space-y-6">
          <PageHeader title="Lịch tuần" description="Đơn online và đơn đặt hộ trên cùng một lịch." />
          <div className="flex flex-wrap items-center gap-2">
            <Button
              variant="outline"
              size="icon"
              aria-label="Tuần trước"
              onClick={() => setWeekStart(weekStart.subtract(7, 'day'))}
            >
              <ChevronLeft />
            </Button>
            <Button
              variant="outline"
              size="icon"
              aria-label="Tuần sau"
              onClick={() => setWeekStart(weekStart.add(7, 'day'))}
            >
              <ChevronRight />
            </Button>
            <span className="font-medium">
              {days[0]!.format('DD/MM')} – {days[6]!.format('DD/MM/YYYY')}
            </span>
          </div>

          {courts.isError || bookings.isError ? (
            <ErrorState
              onRetry={() => {
                void courts.refetch()
                void bookings.refetch()
              }}
            />
          ) : courts.isPending || bookings.isPending ? (
            <Skeleton className="h-96 w-full" />
          ) : courts.data.length === 0 ? (
            <EmptyState title="Chưa có sân con" />
          ) : (
            <div className="overflow-x-auto rounded-md border bg-card">
              <table className="w-full min-w-[56rem] table-fixed border-collapse text-sm">
                <thead>
                  <tr className="bg-muted/50">
                    <th className="w-28 px-2 py-2 text-left font-medium">Sân</th>
                    {days.map((day) => (
                      <th
                        key={day.valueOf()}
                        className={cn(
                          'px-2 py-2 text-left font-medium',
                          day.isSame(dayjs(), 'day') && 'text-court-green',
                        )}
                      >
                        {day.format('dd DD/MM')}
                      </th>
                    ))}
                  </tr>
                </thead>
                <tbody>
                  {courts.data.map((court, courtIndex) => (
                    <tr key={court.id} className="border-t align-top">
                      <th scope="row" className="px-2 py-2 text-left font-medium">
                        {court.name}
                        {court.hidden && (
                          <span className="block text-xs font-normal text-muted-foreground">Đang ẩn</span>
                        )}
                      </th>
                      {days.map((day) => {
                        const key = day.format('YYYY-MM-DD')
                        const dayBookings = items
                          .filter(
                            (booking) =>
                              booking.courtId === court.id && businessDate(booking.startAt) === key,
                          )
                          .sort((a, b) => a.startAt.localeCompare(b.startAt))
                        const dayBlocks = (blocks[courtIndex]?.data ?? []).filter(
                          (block) => businessDate(block.startAt) === key,
                        )
                        return (
                          <td key={key} className="space-y-1 border-l px-1.5 py-1.5">
                            {dayBlocks.map((block) => (
                              <div
                                key={block.id}
                                className="rounded-[3px] bg-slot-blocked px-1.5 py-1 text-xs"
                                title={block.reason}
                              >
                                {formatTime(block.startAt)}–{formatTime(block.endAt)} · Khóa
                              </div>
                            ))}
                            {dayBookings.map((booking) => (
                              <button
                                key={booking.id}
                                type="button"
                                onClick={() => setOpenBooking(booking)}
                                className={cn(
                                  'block w-full rounded-[3px] border px-1.5 py-1 text-left text-xs transition-opacity hover:opacity-80',
                                  BOOKING_STATUS_VIEW[booking.status].className,
                                )}
                              >
                                <span className="block font-medium tabular">
                                  {formatTime(booking.startAt)}–{formatTime(booking.endAt)}
                                </span>
                                <span className="block truncate">
                                  {booking.member?.fullName ?? booking.guest?.fullName}
                                </span>
                              </button>
                            ))}
                          </td>
                        )
                      })}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          <Dialog open={!!openBooking} onOpenChange={(open) => !open && setOpenBooking(null)}>
            <DialogContent className="sm:max-w-2xl">
              <DialogHeader>
                <DialogTitle>Chi tiết đơn</DialogTitle>
              </DialogHeader>
              {current && <OwnerBookingRow booking={current} expanded />}
            </DialogContent>
          </Dialog>
        </div>
      )}
    </OwnerVenueGuard>
  )
}
