import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, Clock } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link, useParams } from 'react-router'
import {
  BOOKING_STATUS_VIEW,
  BookingStatusBadge,
  InvoiceTable,
  bookingQueries,
  canContinuePayment,
  durationMinutes,
  formatDuration,
} from '@/entities/booking'
import { REFUND_REASON_LABEL, RefundStatusBadge } from '@/entities/refund'
import { CancelBookingButton } from '@/features/cancel-booking'
import { ConfirmRefundButton } from '@/features/confirm-refund-received'
import { ReviewSection } from '@/features/write-review'
import { isApiError } from '@/shared/api'
import { routes } from '@/shared/config'
import { useTopic } from '@/shared/realtime'
import {
  formatDate,
  formatDateTime,
  formatDurationLong,
  formatTime,
  formatVnd,
  useCountdown,
} from '@/shared/lib'
import { Button, DetailList, EmptyState, ErrorState, Skeleton } from '@/shared/ui'

function Panel({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section className="space-y-3 rounded-md border bg-card p-4 sm:p-5">
      <h2 className="font-semibold">{title}</h2>
      {children}
    </section>
  )
}

/** UC-07 (B-03, B-04) — chi tiết đơn: thông tin sân, giờ, hóa đơn, trạng thái, lịch sử, hoàn tiền, đánh giá. */
export function BookingDetailPage() {
  const { bookingId = '' } = useParams()
  const queryClient = useQueryClient()
  const { data: booking, isPending, isError, error, refetch } = useQuery(bookingQueries.detail(bookingId))
  const refresh = () =>
    void queryClient.invalidateQueries({ queryKey: bookingQueries.detail(bookingId).queryKey })
  useTopic<{ bookingId: string }>(
    '/user/queue/bookings',
    (event) => event.bookingId === bookingId && refresh(),
    refresh,
  )
  const approvalLeft = useCountdown(booking?.status === 'PAID' ? booking.approvalDeadline : null)

  if (isPending) {
    return (
      <div className="container-page max-w-4xl space-y-4 py-10">
        <Skeleton className="h-10 w-1/2" />
        <Skeleton className="h-48 w-full" />
      </div>
    )
  }
  if (isError) {
    return (
      <div className="container-page max-w-4xl py-10">
        {isApiError(error, 'RESOURCE_NOT_FOUND') ? (
          <EmptyState
            title="Không tìm thấy đơn"
            description="Đơn không tồn tại hoặc không thuộc tài khoản của bạn."
          />
        ) : (
          <ErrorState onRetry={() => void refetch()} />
        )}
      </div>
    )
  }

  const refund = booking.refund

  return (
    <div className="container-page max-w-4xl space-y-6 py-8 sm:py-10">
      <Button asChild variant="ghost" size="sm" className="-ml-2">
        <Link to={routes.bookings}>
          <ArrowLeft /> Lịch đặt của tôi
        </Link>
      </Button>

      <header className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="text-sm text-muted-foreground tabular">Mã đơn {booking.bookingCode}</p>
          <h1 className="text-2xl font-semibold tracking-[-0.02em] sm:text-3xl">{booking.place.venueName}</h1>
          <p className="text-muted-foreground">
            {booking.place.courtName} · {formatTime(booking.startAt)}–{formatTime(booking.endAt)},{' '}
            {formatDate(booking.startAt)}
          </p>
        </div>
        <BookingStatusBadge status={booking.status} className="text-sm" />
      </header>

      {canContinuePayment(booking) && (
        <div className="flex flex-col gap-3 rounded-md border border-warning/50 bg-warning/10 p-4 sm:flex-row sm:items-center">
          <Clock className="size-5 shrink-0" />
          <p className="flex-1 text-sm">
            Đơn đang giữ chỗ chờ thanh toán. Hoàn tất chuyển khoản trước khi hết giờ giữ.
          </p>
          <Button asChild>
            <Link to={routes.bookingPayment(booking.id)}>Tiếp tục thanh toán</Link>
          </Button>
        </div>
      )}

      {booking.status === 'PAID' && booking.approvalDeadline && (
        <div className="rounded-md border border-court-blue/30 bg-court-blue/10 p-4 text-sm">
          Đã thanh toán, đang chờ chủ sân xác nhận trước{' '}
          <strong>{formatDateTime(booking.approvalDeadline)}</strong>
          {approvalLeft > 0 && <> (còn {formatDurationLong(approvalLeft)})</>}. Quá hạn mà chủ sân chưa duyệt,
          đơn tự hủy và bạn được hoàn 100%.
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-[1fr_20rem]">
        <div className="min-w-0 space-y-6">
          <Panel title="Thông tin đặt sân">
            <DetailList
              items={[
                ['Địa điểm', `${booking.place.venueName} — ${booking.place.venueAddress}`],
                ['Sân', `${booking.place.courtName} (${booking.place.sportName})`],
                [
                  'Thời gian',
                  `${formatTime(booking.startAt)}–${formatTime(booking.endAt)}, ${formatDate(booking.startAt)}`,
                ],
                ['Thời lượng', formatDuration(durationMinutes(booking))],
                ['Đặt lúc', formatDateTime(booking.createdAt)],
                ...(booking.paidAt
                  ? [['Thanh toán lúc', formatDateTime(booking.paidAt)] as [string, string]]
                  : []),
                ...(booking.confirmedAt
                  ? [['Xác nhận lúc', formatDateTime(booking.confirmedAt)] as [string, string]]
                  : []),
                ...(booking.cancelReason ? [['Lý do hủy', booking.cancelReason] as [string, string]] : []),
                ...(booking.note ? [['Ghi chú', booking.note] as [string, string]] : []),
              ]}
            />
          </Panel>

          <Panel title="Hóa đơn">
            <InvoiceTable invoice={booking.invoice} />
          </Panel>

          {refund && (
            <Panel title="Hoàn tiền">
              <div className="flex flex-wrap items-center gap-2">
                <RefundStatusBadge refund={refund} />
                <span className="text-sm text-muted-foreground">{REFUND_REASON_LABEL[refund.reason]}</span>
              </div>
              <DetailList
                items={[
                  ['Số tiền hoàn', formatVnd(refund.amountDue)],
                  ['Hạn hoàn', formatDateTime(refund.dueAt)],
                  ...(refund.ownerConfirmedAt
                    ? [
                        [
                          'Chủ sân đã hoàn',
                          `${formatVnd(refund.refundedAmount ?? refund.amountDue)} lúc ${formatDateTime(refund.refundedAt ?? refund.ownerConfirmedAt)}`,
                        ] as [string, string],
                      ]
                    : []),
                  ...(refund.transferReference
                    ? [['Mã giao dịch', refund.transferReference] as [string, string]]
                    : []),
                  ...(refund.memberConfirmedAt
                    ? [['Bạn xác nhận lúc', formatDateTime(refund.memberConfirmedAt)] as [string, string]]
                    : []),
                ]}
              />
              {refund.status === 'PENDING' && (
                <p className="text-sm text-muted-foreground">
                  Chủ sân sẽ chuyển khoản hoàn 100% cho bạn trước hạn. Quá hạn, quản trị viên sẽ vào cuộc xử
                  lý.
                </p>
              )}
              <ConfirmRefundButton refund={refund} bookingId={booking.id} />
            </Panel>
          )}

          {booking.status === 'COMPLETED' && (
            <Panel title="Đánh giá của bạn">
              <ReviewSection booking={booking} />
            </Panel>
          )}
        </div>

        <aside className="space-y-6">
          {['HOLD', 'PAYMENT_GRACE', 'PAID', 'CONFIRMED'].includes(booking.status) && (
            <Panel title="Thao tác">
              <CancelBookingButton booking={booking} />
            </Panel>
          )}
          {booking.statusHistory && booking.statusHistory.length > 0 && (
            <Panel title="Lịch sử trạng thái">
              <ol className="space-y-3 border-l pl-4">
                {booking.statusHistory.map((event, index) => (
                  <li key={index} className="relative text-sm">
                    <span
                      className="absolute top-1.5 -left-[1.3rem] size-2 rounded-full bg-foreground"
                      aria-hidden
                    />
                    <p className="font-medium">{BOOKING_STATUS_VIEW[event.status].label}</p>
                    <p className="text-xs text-muted-foreground">{formatDateTime(event.occurredAt)}</p>
                    {event.note && <p className="text-xs text-muted-foreground">{event.note}</p>}
                  </li>
                ))}
              </ol>
            </Panel>
          )}
          <Button asChild variant="outline" className="w-full">
            <Link to={routes.venueDetail(booking.place.venueId)}>Xem trang sân</Link>
          </Button>
        </aside>
      </div>
    </div>
  )
}
