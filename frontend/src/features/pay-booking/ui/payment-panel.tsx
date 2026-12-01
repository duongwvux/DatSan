import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, CheckCircle2, Clock, Copy, Loader2, TimerOff } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router'
import { toast } from 'sonner'
import { bookingApi, bookingQueries, type Booking } from '@/entities/booking'
import { courtQueries } from '@/entities/court'
import { paymentApi, paymentQueries } from '@/entities/payment'
import { errorMessage } from '@/shared/api'
import { routes } from '@/shared/config'
import { useTopic } from '@/shared/realtime'
import {
  formatCountdown,
  formatDate,
  formatDateTime,
  formatTime,
  formatVnd,
  useCountdown,
} from '@/shared/lib'
import { Button, ConfirmDialog, DetailList, Skeleton } from '@/shared/ui'
import { paymentPhase } from '../model/payment-phase'

const HOLD_SECONDS = 5 * 60

function CopyValue({ value, label }: { value: string; label: string }) {
  return (
    <span className="inline-flex items-center gap-1.5">
      <span className="font-semibold tabular">{value}</span>
      <button
        type="button"
        aria-label={`Sao chép ${label}`}
        className="rounded p-1 text-muted-foreground hover:bg-accent hover:text-foreground"
        onClick={() => {
          void navigator.clipboard?.writeText(value)
          toast.success(`Đã sao chép ${label}`)
        }}
      >
        <Copy className="size-3.5" />
      </button>
    </span>
  )
}

/**
 * UC-06 (B-02, B-11): mã VietQR + đếm ngược 5 phút; hết giờ thì ẩn QR và đếm 90 giây chờ đối soát;
 * nhận realtime (hoặc polling dự phòng) khi đơn sang PAID thì chuyển sang chi tiết đơn.
 */
export function PaymentPanel({ booking }: { booking: Booking }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [confirmCancel, setConfirmCancel] = useState(false)
  const holdLeft = useCountdown(booking.status === 'HOLD' ? booking.holdExpiresAt : null)
  const graceLeft = useCountdown(booking.graceExpiresAt)
  const phase = paymentPhase(booking)

  const refresh = () =>
    void queryClient.invalidateQueries({ queryKey: bookingQueries.detail(booking.id).queryKey })
  useTopic<{ bookingId: string }>(
    '/user/queue/bookings',
    (event) => {
      if (event.bookingId === booking.id) refresh()
    },
    refresh,
  )

  const payment = useQuery({
    ...paymentQueries.current(booking.id),
    // POST trả lại đúng yêu cầu cũ nếu đã có (mục 4.3), nên dùng làm queryFn an toàn.
    queryFn: () => paymentApi.create(booking.id),
    enabled: phase === 'hold',
    retry: false,
  })

  const cancel = useMutation({
    mutationFn: () => bookingApi.cancel(booking.id, 'Thành viên hủy khi đang thanh toán'),
    onSuccess: (updated) => {
      queryClient.setQueryData(bookingQueries.detail(booking.id).queryKey, updated)
      void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
      toast.success('Đã hủy đơn và nhả khung giờ.')
      navigate(routes.venueDetail(booking.place.venueId))
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  // Đơn đã thanh toán → sang chi tiết đơn, báo chờ chủ sân xác nhận kèm hạn duyệt.
  useEffect(() => {
    if (phase !== 'paid') return
    toast.success(
      booking.approvalDeadline
        ? `Thanh toán thành công. Chủ sân sẽ xác nhận trước ${formatDateTime(booking.approvalDeadline)}.`
        : 'Thanh toán thành công.',
    )
    navigate(routes.bookingDetail(booking.id), { replace: true })
  }, [phase, booking.id, booking.approvalDeadline, navigate])

  // Hết hạn hẳn → tự quay về bước chọn giờ sau vài giây.
  useEffect(() => {
    if (phase !== 'expired') return
    refresh()
    const timer = window.setTimeout(() => navigate(routes.venueDetail(booking.place.venueId)), 8000)
    return () => window.clearTimeout(timer)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [phase])

  // Vừa chuyển sang grace phía client → tải lại để đồng bộ trạng thái server.
  useEffect(() => {
    if (phase === 'grace') refresh()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [phase])

  const summary = (
    <DetailList
      items={[
        ['Mã đơn', <CopyValue key="code" value={booking.bookingCode} label="mã đơn" />],
        ['Sân', `${booking.place.venueName} — ${booking.place.courtName}`],
        [
          'Khung giờ',
          `${formatTime(booking.startAt)}–${formatTime(booking.endAt)}, ${formatDate(booking.startAt)}`,
        ],
        ['Tổng tiền', formatVnd(booking.invoice.totalAmount)],
      ]}
    />
  )

  if (phase === 'paid') {
    return (
      <div className="flex items-center gap-3 rounded-md border bg-card p-6">
        <CheckCircle2 className="size-6 text-success" />
        <p>Thanh toán thành công. Đang chuyển sang chi tiết đơn…</p>
      </div>
    )
  }

  if (phase === 'expired' || phase === 'cancelled') {
    return (
      <div className="space-y-4 rounded-md border bg-card p-6">
        <div className="flex items-center gap-3">
          <TimerOff className="size-6 text-destructive" />
          <h2 className="text-lg font-semibold">
            {phase === 'expired' ? 'Đơn đã hết hạn giữ chỗ' : 'Đơn đã bị hủy'}
          </h2>
        </div>
        <p className="text-sm text-muted-foreground">
          {phase === 'expired'
            ? 'Chưa nhận được thanh toán trong thời gian giữ chỗ nên khung giờ đã được nhả cho người khác. Nếu bạn đã lỡ chuyển khoản, hãy liên hệ chủ sân để được hoàn tiền.'
            : 'Khung giờ đã được nhả.'}
        </p>
        {summary}
        <Button onClick={() => navigate(routes.venueDetail(booking.place.venueId))}>Chọn lại giờ</Button>
      </div>
    )
  }

  if (phase === 'grace') {
    return (
      <div className="space-y-4 rounded-md border border-warning/50 bg-card p-6">
        <div className="flex items-center gap-3">
          <AlertTriangle className="size-6 text-warning" />
          <h2 className="text-lg font-semibold">Đã hết 5 phút giữ chỗ</h2>
        </div>
        <p className="text-sm">
          Không chuyển khoản thêm nữa. Nếu bạn vừa chuyển, hệ thống đang đối soát giao dịch — vui lòng chờ.
        </p>
        <p
          className="text-4xl font-semibold tabular"
          aria-live="polite"
          aria-label={`Còn ${graceLeft} giây đối soát`}
        >
          {formatCountdown(graceLeft)}
        </p>
        {summary}
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={() => navigate(routes.bookingDetail(booking.id))}>
            Quay lại
          </Button>
          <Button variant="destructive" onClick={() => setConfirmCancel(true)}>
            Hủy đơn
          </Button>
        </div>
        <ConfirmDialog
          open={confirmCancel}
          onOpenChange={setConfirmCancel}
          title="Hủy đơn đang chờ đối soát?"
          description="Nếu bạn đã chuyển khoản, hãy chờ hết thời gian đối soát thay vì hủy. Hủy bây giờ không phát sinh hoàn tiền tự động."
          confirmLabel="Hủy đơn"
          destructive
          pending={cancel.isPending}
          onConfirm={() => cancel.mutate()}
        />
      </div>
    )
  }

  // phase === 'hold'
  const request = payment.data
  return (
    <div className="grid gap-6 rounded-md border bg-card p-4 sm:p-6 md:grid-cols-[auto_1fr]">
      <div className="mx-auto w-full max-w-64 space-y-2 text-center md:mx-0">
        {payment.isPending ? (
          <Skeleton className="aspect-square w-full" />
        ) : request ? (
          <img
            src={request.qrImageUrl}
            alt={`Mã VietQR chuyển ${formatVnd(request.amount)} tới ${request.accountHolder}, nội dung ${request.transferContent}`}
            className="aspect-square w-full rounded-md border bg-white object-contain p-2"
          />
        ) : (
          <p className="rounded-md border border-dashed p-6 text-sm text-destructive">
            {errorMessage(payment.error, 'Chưa tạo được mã thanh toán.')}
          </p>
        )}
        <p className="text-xs text-muted-foreground">Quét bằng ứng dụng ngân hàng</p>
      </div>

      <div className="space-y-4">
        <div>
          <p className="flex items-center gap-2 text-sm text-muted-foreground">
            <Clock className="size-4" /> Giữ chỗ cho bạn còn
          </p>
          <p className="text-5xl font-semibold tracking-[-0.03em] tabular" aria-live="off">
            {formatCountdown(holdLeft)}
          </p>
          <div className="mt-2 h-1.5 overflow-clip rounded-full bg-muted" aria-hidden>
            <div
              className="h-full bg-court-green transition-[width] duration-1000 ease-linear"
              style={{ width: `${(holdLeft / HOLD_SECONDS) * 100}%` }}
            />
          </div>
        </div>

        {request && (
          <DetailList
            items={[
              ['Số tiền', <CopyValue key="amount" value={String(request.amount)} label="số tiền" />],
              [
                'Nội dung',
                <CopyValue key="content" value={request.transferContent} label="nội dung chuyển khoản" />,
              ],
              ['Ngân hàng', request.bankName],
              [
                'Số tài khoản',
                <CopyValue key="account" value={request.accountNumber} label="số tài khoản" />,
              ],
              ['Chủ tài khoản', request.accountHolder],
            ]}
          />
        )}
        <p className="text-sm text-muted-foreground">
          Chuyển đúng <strong className="text-foreground">{formatVnd(booking.invoice.totalAmount)}</strong>{' '}
          với nội dung <strong className="text-foreground">{booking.bookingCode}</strong>. Chuyển thiếu hoặc
          sai nội dung sẽ không được ghi nhận.
        </p>
        {summary}
        <div className="flex flex-wrap items-center gap-2">
          <Button variant="outline" onClick={() => setConfirmCancel(true)}>
            Hủy đơn
          </Button>
          <span className="flex items-center gap-2 text-sm text-muted-foreground">
            <Loader2 className="size-4 animate-spin" />
            Đang chờ xác nhận chuyển khoản…
          </span>
        </div>
      </div>

      <ConfirmDialog
        open={confirmCancel}
        onOpenChange={setConfirmCancel}
        title="Hủy đơn đang giữ chỗ?"
        description="Khung giờ sẽ được nhả cho người khác. Đơn chưa thanh toán nên không phát sinh hoàn tiền."
        confirmLabel="Hủy đơn"
        destructive
        pending={cancel.isPending}
        onConfirm={() => cancel.mutate()}
      />
    </div>
  )
}
