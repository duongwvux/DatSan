import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query'
import { ClipboardList, UserPlus } from 'lucide-react'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import {
  BOOKING_STATUSES,
  BOOKING_STATUS_VIEW,
  BOOKING_TYPE_LABEL,
  bookingQueries,
  type BookingStatus,
  type BookingType,
  type OwnerBookingParams,
} from '@/entities/booking'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { useTopic } from '@/shared/realtime'
import {
  Button,
  EmptyState,
  ErrorState,
  Input,
  Label,
  NativeSelect,
  PageHeader,
  Pagination,
  Skeleton,
} from '@/shared/ui'
import { GuestBookingDialog } from './guest-booking-dialog'
import { OwnerBookingRow } from '@/widgets/owner-booking-row'

/** UC-12 — đơn tại sân (GET /owner/bookings?status=&type=&from=&to=) và đặt hộ khách. */
export function OwnerBookingsPage() {
  const queryClient = useQueryClient()
  const [search, setSearch] = useSearchParams()
  const [guestOpen, setGuestOpen] = useState(false)
  const params: OwnerBookingParams = {
    status: (search.get('status') as BookingStatus) || undefined,
    type: (search.get('type') as BookingType) || undefined,
    from: search.get('from') || undefined,
    to: search.get('to') || undefined,
    page: Number(search.get('page') ?? 0),
    size: 10,
  }
  const { data, isPending, isError, refetch } = useQuery({
    ...bookingQueries.ownerList(params),
    placeholderData: keepPreviousData,
  })
  const refresh = () => void queryClient.invalidateQueries({ queryKey: bookingQueries.ownerAll() })
  useTopic('/user/queue/owner-bookings', refresh, refresh)

  const setParam = (key: string, value: string) => {
    const next = new URLSearchParams(search)
    if (value) next.set(key, value)
    else next.delete(key)
    next.delete('page')
    setSearch(next)
  }

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="space-y-6">
          <PageHeader
            title="Đơn đặt"
            description="Đơn chờ duyệt luôn ở đầu danh sách."
            actions={
              <Button onClick={() => setGuestOpen(true)}>
                <UserPlus /> Đặt hộ khách
              </Button>
            }
          />
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div className="space-y-2">
              <Label htmlFor="filter-status">Trạng thái</Label>
              <NativeSelect
                id="filter-status"
                value={params.status ?? ''}
                onChange={(event) => setParam('status', event.target.value)}
              >
                <option value="">Tất cả</option>
                {BOOKING_STATUSES.map((status) => (
                  <option key={status} value={status}>
                    {BOOKING_STATUS_VIEW[status].label}
                  </option>
                ))}
              </NativeSelect>
            </div>
            <div className="space-y-2">
              <Label htmlFor="filter-type">Loại đơn</Label>
              <NativeSelect
                id="filter-type"
                value={params.type ?? ''}
                onChange={(event) => setParam('type', event.target.value)}
              >
                <option value="">Tất cả</option>
                {(Object.keys(BOOKING_TYPE_LABEL) as BookingType[]).map((type) => (
                  <option key={type} value={type}>
                    {BOOKING_TYPE_LABEL[type]}
                  </option>
                ))}
              </NativeSelect>
            </div>
            <div className="space-y-2">
              <Label htmlFor="filter-from">Chơi từ ngày</Label>
              <Input
                id="filter-from"
                type="date"
                value={params.from ?? ''}
                onChange={(event) => setParam('from', event.target.value)}
              />
            </div>
            <div className="space-y-2">
              <Label htmlFor="filter-to">Đến ngày</Label>
              <Input
                id="filter-to"
                type="date"
                value={params.to ?? ''}
                onChange={(event) => setParam('to', event.target.value)}
              />
            </div>
          </div>

          {isError ? (
            <ErrorState onRetry={() => void refetch()} />
          ) : isPending ? (
            <div className="space-y-2">
              {Array.from({ length: 4 }, (_, index) => (
                <Skeleton key={index} className="h-28 w-full" />
              ))}
            </div>
          ) : data.items.length === 0 ? (
            <EmptyState icon={ClipboardList} title="Không có đơn phù hợp" description="Thử đổi bộ lọc." />
          ) : (
            <>
              <div className="space-y-2">
                {data.items.map((booking) => (
                  <OwnerBookingRow key={booking.id} booking={booking} />
                ))}
              </div>
              <Pagination
                page={data.page}
                totalPages={data.totalPages}
                onChange={(page) => {
                  const next = new URLSearchParams(search)
                  next.set('page', String(page))
                  setSearch(next)
                }}
              />
            </>
          )}
          <GuestBookingDialog open={guestOpen} onOpenChange={setGuestOpen} />
        </div>
      )}
    </OwnerVenueGuard>
  )
}
