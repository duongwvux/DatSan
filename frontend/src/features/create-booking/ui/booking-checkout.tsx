import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { AlertTriangle, ChevronLeft, Loader2, TicketPercent } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import {
  InvoiceTable,
  bookingApi,
  bookingQueries,
  durationMinutes,
  formatDuration,
  type Booking,
} from '@/entities/booking'
import { courtQueries } from '@/entities/court'
import type { CurrentUser } from '@/entities/session'
import { routes } from '@/shared/config'
import { formatDate, formatTime, formatVnd, newIdempotencyKey } from '@/shared/lib'
import {
  Button,
  DetailList,
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
  FormAlert,
  Input,
  Label,
  Skeleton,
  Textarea,
} from '@/shared/ui'
import { createBookingErrorMessage } from '../model/booking-errors'

export interface CheckoutSelection {
  courtId: string
  courtName: string
  startAt: string
  endAt: string
}

/**
 * UC-05 (B-01): báo giá (POST /booking-quotes) kèm mã giảm giá → xem lại → xác nhận tạo đơn
 * (POST /bookings + Idempotency-Key) → chuyển sang trang thanh toán.
 */
export function BookingCheckout({
  selection,
  venueName,
  user,
  onReset,
}: {
  selection: CheckoutSelection
  venueName: string
  user: CurrentUser
  onReset: () => void
}) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [step, setStep] = useState<'quote' | 'review'>('quote')
  const [codeInput, setCodeInput] = useState('')
  const [discountCode, setDiscountCode] = useState<string | null>(null)
  const [note, setNote] = useState('')
  const [failure, setFailure] = useState<ReturnType<typeof createBookingErrorMessage> | null>(null)
  /** Một khóa cho mỗi lần xác nhận; giữ nguyên khi bấm lại để không tạo trùng đơn. */
  const idempotencyKey = useRef(newIdempotencyKey())

  const quoteRequest = {
    courtId: selection.courtId,
    startAt: selection.startAt,
    endAt: selection.endAt,
    discountCode,
  }
  const quote = useQuery({
    queryKey: ['booking-quote', quoteRequest],
    queryFn: () => bookingApi.quote(quoteRequest),
    retry: false,
    staleTime: 0,
  })
  const quoteError = quote.error ? createBookingErrorMessage(quote.error) : null

  const create = useMutation({
    mutationFn: () =>
      bookingApi.create({ ...quoteRequest, note: note.trim() || undefined }, idempotencyKey.current),
    onSuccess: (booking: Booking) => {
      queryClient.setQueryData(bookingQueries.detail(booking.id).queryKey, booking)
      void queryClient.invalidateQueries({ queryKey: bookingQueries.all() })
      void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
      navigate(routes.bookingPayment(booking.id))
    },
    onError: (error) => {
      idempotencyKey.current = newIdempotencyKey()
      setFailure(createBookingErrorMessage(error))
      void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
    },
  })

  const applyCode = (event: FormEvent) => {
    event.preventDefault()
    setDiscountCode(codeInput.trim().toUpperCase() || null)
  }

  const minutes = durationMinutes(selection)

  return (
    <div className="space-y-4 rounded-md border bg-card p-4 sm:p-5">
      {step === 'quote' ? (
        <>
          <div>
            <p className="text-sm text-muted-foreground">Khung giờ đã chọn</p>
            <p className="text-lg font-semibold">
              {selection.courtName} · {formatTime(selection.startAt)}–{formatTime(selection.endAt)}
            </p>
            <p className="text-sm text-muted-foreground">
              {formatDate(selection.startAt)} · {formatDuration(minutes)}
            </p>
          </div>

          {quote.isPending ? (
            <div className="space-y-2">
              <Skeleton className="h-4 w-full" />
              <Skeleton className="h-4 w-2/3" />
              <Skeleton className="h-6 w-1/2" />
            </div>
          ) : quote.data ? (
            <>
              <InvoiceTable invoice={quote.data.invoice} />
              {quote.data.quotaWarning && (
                <FormAlert tone="info">
                  Bạn đã có 2 đơn được xác nhận trong hôm nay. Chủ sân có thể không duyệt thêm đơn tạo trong
                  ngày.
                </FormAlert>
              )}
            </>
          ) : null}

          <form onSubmit={applyCode} className="space-y-2">
            <Label htmlFor="discount-code">Mã giảm giá (tối đa 1 mã)</Label>
            <div className="flex gap-2">
              <div className="relative flex-1">
                <TicketPercent className="absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
                <Input
                  id="discount-code"
                  value={codeInput}
                  onChange={(event) => setCodeInput(event.target.value)}
                  placeholder="Nhập mã"
                  className="pl-9 uppercase"
                  aria-invalid={quoteError?.field === 'discountCode'}
                />
              </div>
              <Button type="submit" variant="outline">
                Áp dụng
              </Button>
              {discountCode && (
                <Button
                  type="button"
                  variant="ghost"
                  onClick={() => {
                    setDiscountCode(null)
                    setCodeInput('')
                  }}
                >
                  Bỏ mã
                </Button>
              )}
            </div>
            {quoteError && (
              <p className="text-sm text-destructive">
                {quoteError.field === 'discountCode'
                  ? quoteError.message
                  : `${quoteError.title}. ${quoteError.message}`}
              </p>
            )}
          </form>

          <div className="space-y-2">
            <Label htmlFor="booking-note">Ghi chú cho chủ sân</Label>
            <Textarea
              id="booking-note"
              rows={2}
              maxLength={500}
              value={note}
              onChange={(event) => setNote(event.target.value)}
              placeholder="Ví dụ: cần thuê thêm vợt"
            />
          </div>

          <div className="flex flex-wrap justify-end gap-2">
            <Button variant="ghost" onClick={onReset}>
              Chọn lại giờ
            </Button>
            <Button disabled={!quote.data || !!quoteError} onClick={() => setStep('review')}>
              Tiếp tục
            </Button>
          </div>
        </>
      ) : (
        <>
          <h3 className="text-lg font-semibold">Xem lại đơn đặt</h3>
          <DetailList
            items={[
              ['Người đặt', `${user.fullName}${user.phone ? ` · ${user.phone}` : ''}`],
              ['Sân', `${venueName} — ${selection.courtName}`],
              [
                'Khung giờ',
                `${formatTime(selection.startAt)}–${formatTime(selection.endAt)}, ${formatDate(selection.startAt)}`,
              ],
              ['Thời lượng', formatDuration(minutes)],
              ['Mã giảm giá', quote.data?.invoice.discountCode ?? 'Không dùng'],
              ['Ghi chú', note.trim() || 'Không có'],
              [
                'Tổng tiền',
                <span key="total" className="text-lg">
                  {formatVnd(quote.data?.invoice.totalAmount ?? 0)}
                </span>,
              ],
            ]}
          />
          <p className="text-sm text-muted-foreground">
            Sau khi xác nhận, sân được giữ cho bạn 5 phút để thanh toán 100% tổng tiền qua VNPAY.
          </p>
          <div className="flex flex-wrap justify-between gap-2">
            <Button variant="outline" onClick={() => setStep('quote')} disabled={create.isPending}>
              <ChevronLeft />
              Quay lại sửa
            </Button>
            <Button onClick={() => create.mutate()} disabled={create.isPending}>
              {create.isPending && <Loader2 className="animate-spin" />}
              Xác nhận và giữ chỗ
            </Button>
          </div>
        </>
      )}

      <Dialog open={!!failure} onOpenChange={(open) => !open && setFailure(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle className="flex items-center gap-2">
              <AlertTriangle className="size-5 text-destructive" />
              {failure?.title}
            </DialogTitle>
            <DialogDescription>{failure?.message}</DialogDescription>
          </DialogHeader>
          <DialogFooter>
            <Button variant="outline" onClick={() => navigate(routes.home)}>
              Về trang chủ
            </Button>
            <Button
              onClick={() => {
                setFailure(null)
                setStep('quote')
                if (failure?.field === 'discountCode') {
                  setDiscountCode(null)
                  setCodeInput('')
                } else onReset()
              }}
            >
              Sửa lại
            </Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  )
}
