import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { toast } from 'sonner'
import { bookingQueries } from '@/entities/booking'
import { refundApi, type Refund } from '@/entities/refund'
import { errorMessage } from '@/shared/api'
import { formatDateTime, formatVnd } from '@/shared/lib'
import { Button, ConfirmDialog } from '@/shared/ui'

/** T20 — thành viên xác nhận đã nhận tiền hoàn (POST /refunds/{id}/member-confirmations). */
export function ConfirmRefundButton({ refund, bookingId }: { refund: Refund; bookingId: string }) {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const confirm = useMutation({
    mutationFn: () => refundApi.memberConfirm(refund.id),
    onSuccess: () => {
      setOpen(false)
      toast.success('Đã xác nhận nhận tiền hoàn. Đơn chuyển sang Đã hoàn tiền.')
      void queryClient.invalidateQueries({ queryKey: bookingQueries.detail(bookingId).queryKey })
      void queryClient.invalidateQueries({ queryKey: bookingQueries.all() })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  if (refund.status !== 'OWNER_CONFIRMED') return null

  return (
    <>
      <Button onClick={() => setOpen(true)}>Tôi đã nhận được tiền</Button>
      <ConfirmDialog
        open={open}
        onOpenChange={setOpen}
        title="Xác nhận đã nhận tiền hoàn?"
        description={
          <>
            Chủ sân báo đã chuyển <strong>{formatVnd(refund.refundedAmount ?? refund.amountDue)}</strong>
            {refund.refundedAt && <> lúc {formatDateTime(refund.refundedAt)}</>}
            {refund.transferReference && <>, mã giao dịch {refund.transferReference}</>}. Chỉ xác nhận khi
            tiền đã vào tài khoản của bạn.
          </>
        }
        confirmLabel="Đã nhận đủ"
        pending={confirm.isPending}
        onConfirm={() => confirm.mutate()}
      />
    </>
  )
}
