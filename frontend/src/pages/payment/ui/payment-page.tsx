import { useQuery } from '@tanstack/react-query'
import { ArrowLeft } from 'lucide-react'
import { Link, useParams } from 'react-router'
import { bookingQueries } from '@/entities/booking'
import { PaymentPanel } from '@/features/pay-booking'
import { isApiError } from '@/shared/api'
import { routes } from '@/shared/config'
import { Button, EmptyState, ErrorState, PageHeader, Skeleton } from '@/shared/ui'

/** UC-06 — trang thanh toán `/me/bookings/:id/payment`. Polling 4 giây làm dự phòng khi realtime lỡ sự kiện. */
export function PaymentPage() {
  const { bookingId = '' } = useParams()
  const { data, isPending, isError, error, refetch } = useQuery({
    ...bookingQueries.detail(bookingId),
    refetchInterval: (query) =>
      query.state.data && ['HOLD', 'PAYMENT_GRACE'].includes(query.state.data.status) ? 4000 : false,
  })

  return (
    <div className="container-page max-w-4xl space-y-6 py-8 sm:py-10">
      <Button asChild variant="ghost" size="sm" className="-ml-2">
        <Link to={routes.bookings}>
          <ArrowLeft /> Lịch đặt của tôi
        </Link>
      </Button>
      <PageHeader title="Thanh toán" description="Chuyển khoản 100% tổng hóa đơn qua mã VietQR." />
      {isPending ? (
        <Skeleton className="h-80 w-full" />
      ) : isError ? (
        isApiError(error, 'RESOURCE_NOT_FOUND') ? (
          <EmptyState title="Không tìm thấy đơn" />
        ) : (
          <ErrorState onRetry={() => void refetch()} />
        )
      ) : (
        <PaymentPanel booking={data} />
      )}
    </div>
  )
}
