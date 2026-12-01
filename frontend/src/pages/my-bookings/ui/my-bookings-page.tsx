import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { CalendarX } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import {
  BOOKING_GROUP_LABEL,
  BookingCard,
  bookingQueries,
  canContinuePayment,
  type BookingGroup,
} from '@/entities/booking'
import { routes } from '@/shared/config'
import { useTopic } from '@/shared/realtime'
import {
  Button,
  EmptyState,
  ErrorState,
  PageHeader,
  Pagination,
  Skeleton,
  Tabs,
  TabsList,
  TabsTrigger,
} from '@/shared/ui'

const GROUPS: BookingGroup[] = ['upcoming', 'played', 'cancelled']

/** UC-07 — lịch đặt của tôi: 3 tab `upcoming` / `played` / `cancelled` (GET /bookings?group=). */
export function MyBookingsPage() {
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const group = (
    GROUPS.includes(params.get('tab') as BookingGroup) ? params.get('tab') : 'upcoming'
  ) as BookingGroup
  const page = Math.max(0, Number(params.get('page') ?? 0))
  const { data, isPending, isError, refetch } = useQuery({
    ...bookingQueries.list(group, page),
    placeholderData: keepPreviousData,
  })

  const refresh = () => void queryClient.invalidateQueries({ queryKey: bookingQueries.all() })
  useTopic('/user/queue/bookings', refresh, refresh)

  return (
    <div className="container-page max-w-4xl space-y-6 py-8 sm:py-10">
      <PageHeader title="Lịch đặt của tôi" />
      <Tabs value={group} onValueChange={(value) => setParams({ tab: value })}>
        <TabsList>
          {GROUPS.map((item) => (
            <TabsTrigger key={item} value={item} className="px-4">
              {BOOKING_GROUP_LABEL[item]}
            </TabsTrigger>
          ))}
        </TabsList>
      </Tabs>

      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <div className="grid gap-4 sm:grid-cols-2">
          {Array.from({ length: 4 }, (_, index) => (
            <Skeleton key={index} className="h-40" />
          ))}
        </div>
      ) : data.items.length === 0 ? (
        <EmptyState
          icon={CalendarX}
          title={
            group === 'upcoming'
              ? 'Chưa có lịch sắp tới'
              : group === 'played'
                ? 'Chưa có trận nào'
                : 'Không có đơn đã hủy'
          }
          action={
            group === 'upcoming' && (
              <Button asChild>
                <Link to={routes.venues}>Tìm sân</Link>
              </Button>
            )
          }
        />
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-2">
            {data.items.map((booking) => (
              <BookingCard
                key={booking.id}
                booking={booking}
                to={routes.bookingDetail(booking.id)}
                footer={
                  canContinuePayment(booking) ? (
                    <Button asChild size="sm" className="w-full">
                      <Link to={routes.bookingPayment(booking.id)}>Tiếp tục thanh toán</Link>
                    </Button>
                  ) : booking.refund?.status === 'OWNER_CONFIRMED' ? (
                    <p className="text-sm font-medium text-court-green">
                      Chủ sân đã hoàn tiền — hãy xác nhận đã nhận
                    </p>
                  ) : booking.status === 'COMPLETED' && !booking.review ? (
                    <p className="text-sm text-muted-foreground">Chưa đánh giá — mở đơn để viết đánh giá</p>
                  ) : undefined
                }
              />
            ))}
          </div>
          <Pagination
            page={data.page}
            totalPages={data.totalPages}
            onChange={(next) => setParams({ tab: group, page: String(next) })}
          />
        </>
      )}
    </div>
  )
}
