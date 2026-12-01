import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { toast } from 'sonner'
import { bookingApi, bookingQueries, checkMemberCancel, type Booking } from '@/entities/booking'
import { courtQueries } from '@/entities/court'
import { ApiError, errorMessage } from '@/shared/api'
import { formatVnd } from '@/shared/lib'
import { Button, ConfirmDialog, Label, Textarea } from '@/shared/ui'

/**
 * UC-07 (B-03): HOLD/PAYMENT_GRACE hủy ngay, không hoàn tiền; PAID/CONFIRMED chỉ khi còn ≥ 12 giờ trước giờ
 * chơi, hoàn 100% trong 24 giờ. Hộp thoại nêu rõ có/không hoàn tiền.
 */
export function CancelBookingButton({ booking }: { booking: Booking }) {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const check = checkMemberCancel(booking)

  const cancel = useMutation({
    mutationFn: () => bookingApi.cancel(booking.id, reason.trim()),
    onSuccess: (updated) => {
      queryClient.setQueryData(bookingQueries.detail(booking.id).queryKey, updated)
      void queryClient.invalidateQueries({ queryKey: bookingQueries.all() })
      void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
      setOpen(false)
      toast.success(updated.refund ? 'Đã hủy đơn. Chủ sân sẽ hoàn tiền trong 24 giờ.' : 'Đã hủy đơn.')
    },
    onError: (error) => {
      toast.error(
        error instanceof ApiError && error.is('BOOKING_CANCELLATION_WINDOW_CLOSED')
          ? 'Đã quá mốc 12 giờ trước giờ chơi nên không thể hủy.'
          : errorMessage(error),
      )
      void queryClient.invalidateQueries({ queryKey: bookingQueries.detail(booking.id).queryKey })
    },
  })

  if (!check.allowed) {
    if (check.reason === 'WINDOW_CLOSED')
      return (
        <p className="text-sm text-muted-foreground">
          Đã quá mốc 12 giờ trước giờ chơi nên không thể tự hủy đơn.
        </p>
      )
    return null
  }

  return (
    <>
      <Button variant="outline" onClick={() => setOpen(true)}>
        Hủy đơn
      </Button>
      <ConfirmDialog
        open={open}
        onOpenChange={setOpen}
        title="Hủy đơn đặt sân?"
        description={
          check.refund ? (
            <>
              Bạn sẽ được hoàn <strong>{formatVnd(booking.invoice.totalAmount)}</strong> (100%). Chủ sân
              chuyển khoản hoàn trong tối đa 24 giờ; khi nhận được tiền, bạn bấm xác nhận trong chi tiết đơn.
            </>
          ) : (
            'Đơn chưa thanh toán nên không phát sinh hoàn tiền. Khung giờ sẽ được nhả cho người khác.'
          )
        }
        confirmLabel="Hủy đơn"
        cancelLabel="Giữ đơn"
        destructive
        pending={cancel.isPending}
        onConfirm={() => cancel.mutate()}
      >
        <div className="space-y-2">
          <Label htmlFor="cancel-reason">Lý do (không bắt buộc)</Label>
          <Textarea
            id="cancel-reason"
            rows={2}
            maxLength={500}
            value={reason}
            onChange={(event) => setReason(event.target.value)}
          />
        </div>
      </ConfirmDialog>
    </>
  )
}
