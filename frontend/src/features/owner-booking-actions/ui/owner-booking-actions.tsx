import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { toast } from 'sonner'
import { bookingQueries, isResultWindowOpen, ownerBookingApi, type OwnerBooking } from '@/entities/booking'
import { courtQueries } from '@/entities/court'
import type { UploadedFile } from '@/shared/api'
import { dayjs, formatVnd, newIdempotencyKey } from '@/shared/lib'
import { Button, ConfirmDialog, FileUpload, FormField, Input, Textarea } from '@/shared/ui'
import { ownerActionErrorMessage } from '../model/owner-errors'

type Dialog = null | 'approve' | 'reject' | 'cancel' | 'attended' | 'absent' | 'guest-complete' | 'receipt'

const digits = (value: string) => value.replace(/\D/g, '')

/**
 * Thao tác đơn của chủ sân (UC-12, UC-13, B-05…B-09): duyệt (Q07), từ chối/hủy kèm lý do,
 * chốt kết quả trong [endAt, endAt + 24h], hủy đơn Guest đã thu tiền kèm dữ liệu hoàn (Q14), khai báo tiền thực nhận.
 */
export function OwnerBookingActions({
  booking,
  size = 'sm',
}: {
  booking: OwnerBooking
  size?: 'sm' | 'default'
}) {
  const queryClient = useQueryClient()
  const [dialog, setDialog] = useState<Dialog>(null)
  const [reason, setReason] = useState('')
  const [amount, setAmount] = useState(String(booking.actualReceived || ''))
  const [refundedAt, setRefundedAt] = useState(() => dayjs().format('YYYY-MM-DDTHH:mm'))
  const [proof, setProof] = useState<UploadedFile[]>([])
  const idempotencyKey = useRef(newIdempotencyKey())
  const isGuest = booking.bookingType === 'OWNER_GUEST_BOOKING'
  const guestPaid = isGuest && booking.actualReceived > 0

  const close = () => {
    setDialog(null)
    setReason('')
  }

  const action = useMutation({
    mutationFn: async (kind: Exclude<Dialog, null>) => {
      switch (kind) {
        case 'approve':
          return ownerBookingApi.approve(booking.id)
        case 'reject':
          return ownerBookingApi.reject(booking.id, reason.trim())
        case 'cancel':
          return ownerBookingApi.cancel(
            booking.id,
            guestPaid
              ? {
                  reason: reason.trim(),
                  refund: {
                    refundedAmount: Number(digits(amount)),
                    refundedAt: dayjs(refundedAt).toISOString(),
                    proofFileId: proof[0]?.id ?? null,
                  },
                }
              : { reason: reason.trim() },
            guestPaid ? idempotencyKey.current : undefined,
          )
        case 'attended':
          return ownerBookingApi.result(booking.id, { attendance: 'ATTENDED' })
        case 'absent':
          return ownerBookingApi.result(booking.id, { attendance: 'ABSENT' })
        case 'guest-complete':
          return ownerBookingApi.result(booking.id, {
            attendance: 'ATTENDED',
            actualReceived: Number(digits(amount)),
          })
        case 'receipt':
          return ownerBookingApi.setReceipt(booking.id, Number(digits(amount)))
      }
    },
    onSuccess: (_data, kind) => {
      const message: Record<Exclude<Dialog, null>, string> = {
        approve: 'Đã duyệt đơn.',
        reject: 'Đã từ chối đơn. Hãy hoàn tiền cho thành viên trong 12 giờ.',
        cancel: guestPaid
          ? 'Đã hủy và ghi nhận hoàn tiền cho khách.'
          : isGuest
            ? 'Đã hủy đơn đặt hộ.'
            : 'Đã hủy đơn. Hãy hoàn tiền cho thành viên trong 12 giờ.',
        attended: 'Đã chốt: khách đến chơi.',
        absent: 'Đã chốt: khách vắng mặt.',
        'guest-complete': 'Đã chốt hoàn thành đơn đặt hộ.',
        receipt: 'Đã cập nhật tiền thực nhận.',
      }
      toast.success(message[kind])
      idempotencyKey.current = newIdempotencyKey()
      close()
    },
    onError: (error) => toast.error(ownerActionErrorMessage(error)),
    onSettled: () => {
      void queryClient.invalidateQueries({ queryKey: bookingQueries.ownerAll() })
      void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
      void queryClient.invalidateQueries({ queryKey: ['owner', 'refunds'] })
      void queryClient.invalidateQueries({ queryKey: ['owner', 'statistics'] })
    },
  })

  const resultOpen = isResultWindowOpen(booking)
  const beforeStart = dayjs().isBefore(booking.startAt)
  const buttons: Array<{
    label: string
    kind: Exclude<Dialog, null>
    variant?: 'outline' | 'destructive' | 'default'
  }> = []
  if (booking.status === 'PAID') {
    buttons.push(
      { label: 'Duyệt', kind: 'approve' },
      { label: 'Từ chối', kind: 'reject', variant: 'outline' },
    )
  }
  if (booking.status === 'CONFIRMED') {
    if (resultOpen) {
      if (isGuest) buttons.push({ label: 'Chốt hoàn thành', kind: 'guest-complete' })
      else
        buttons.push(
          { label: 'Khách đã đến', kind: 'attended' },
          { label: 'Khách vắng', kind: 'absent', variant: 'outline' },
        )
    }
    if (isGuest && beforeStart) buttons.push({ label: 'Tiền đã thu', kind: 'receipt', variant: 'outline' })
    if (!isGuest || beforeStart) buttons.push({ label: 'Hủy đơn', kind: 'cancel', variant: 'outline' })
  }
  if (buttons.length === 0) return null

  const pending = action.isPending
  const needReason = dialog === 'reject' || dialog === 'cancel'
  const needAmount = dialog === 'guest-complete' || dialog === 'receipt' || (dialog === 'cancel' && guestPaid)
  const confirmDisabled =
    (needReason && !reason.trim()) ||
    (needAmount && !digits(amount) && dialog !== 'receipt') ||
    (dialog === 'cancel' && guestPaid && Number(digits(amount)) !== booking.actualReceived)

  const titles: Record<Exclude<Dialog, null>, string> = {
    approve: `Duyệt đơn ${booking.bookingCode}?`,
    reject: `Từ chối đơn ${booking.bookingCode}?`,
    cancel: `Hủy đơn ${booking.bookingCode}?`,
    attended: 'Xác nhận khách đã đến chơi?',
    absent: 'Xác nhận khách vắng mặt?',
    'guest-complete': 'Chốt hoàn thành đơn đặt hộ',
    receipt: 'Khai báo tiền đã thu của khách',
  }

  const descriptions: Partial<Record<Exclude<Dialog, null>, string>> = {
    approve: 'Thành viên sẽ nhận thông báo đơn đã được xác nhận.',
    reject: `Thành viên được hoàn 100% (${formatVnd(booking.invoice.totalAmount)}). Bạn cần chuyển hoàn trong 12 giờ.`,
    cancel: isGuest
      ? guestPaid
        ? `Khách đã trả ${formatVnd(booking.actualReceived)}. Nhập đúng số tiền đã hoàn và thời điểm hoàn để hủy.`
        : 'Đơn đặt hộ chưa thu tiền, hủy không phát sinh hoàn tiền.'
      : `Thành viên được hoàn 100% (${formatVnd(booking.invoice.totalAmount)}) trong 12 giờ.`,
    attended: 'Đơn chuyển sang Đã chơi và được tính hoa hồng 30% trên tiền thực nhận.',
    absent: 'Đơn chuyển sang Vắng mặt, không hoàn tiền; vẫn tính hoa hồng trên tiền thực nhận.',
    'guest-complete': 'Đơn đặt hộ luôn chốt Hoàn thành. Nhập số tiền thực nhận từ khách để tính hoa hồng.',
  }

  return (
    <>
      <div className="flex flex-wrap gap-2">
        {buttons.map((button) => (
          <Button
            key={button.kind}
            size={size}
            variant={button.variant ?? 'default'}
            onClick={() => {
              setAmount(button.kind === 'cancel' ? '' : String(booking.actualReceived || ''))
              setDialog(button.kind)
            }}
          >
            {button.label}
          </Button>
        ))}
      </div>
      <ConfirmDialog
        open={dialog !== null}
        onOpenChange={(open) => !open && close()}
        title={dialog ? titles[dialog] : ''}
        description={dialog ? descriptions[dialog] : undefined}
        destructive={dialog === 'reject' || dialog === 'cancel'}
        pending={pending}
        confirmDisabled={confirmDisabled}
        onConfirm={() => dialog && action.mutate(dialog)}
      >
        {needReason && (
          <FormField label="Lý do" htmlFor="owner-reason" required hint="Thành viên sẽ thấy lý do này.">
            <Textarea
              id="owner-reason"
              rows={3}
              maxLength={500}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Ví dụ: sân bảo trì đột xuất"
            />
          </FormField>
        )}
        {needAmount && (
          <FormField
            label={dialog === 'cancel' ? 'Số tiền đã hoàn (đồng)' : 'Tiền thực nhận (đồng)'}
            htmlFor="owner-amount"
            required={dialog !== 'receipt'}
            hint={dialog === 'cancel' ? `Phải bằng ${formatVnd(booking.actualReceived)}` : undefined}
          >
            <Input
              id="owner-amount"
              inputMode="numeric"
              value={amount ? Number(digits(amount)).toLocaleString('vi-VN') : ''}
              onChange={(event) => setAmount(digits(event.target.value))}
            />
          </FormField>
        )}
        {dialog === 'cancel' && guestPaid && (
          <>
            <FormField label="Thời điểm hoàn" htmlFor="owner-refunded-at" required>
              <Input
                id="owner-refunded-at"
                type="datetime-local"
                value={refundedAt}
                onChange={(event) => setRefundedAt(event.target.value)}
              />
            </FormField>
            <FormField label="Chứng từ (không bắt buộc)">
              <FileUpload purpose="REFUND_PROOF" kind="document" value={proof} onChange={setProof} />
            </FormField>
          </>
        )}
      </ConfirmDialog>
    </>
  )
}
