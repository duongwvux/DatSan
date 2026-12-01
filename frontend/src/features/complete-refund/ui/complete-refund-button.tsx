import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { toast } from 'sonner'
import { refundApi, refundQueries, type RefundListItem } from '@/entities/refund'
import { ApiError, errorMessage, type UploadedFile } from '@/shared/api'
import { dayjs, formatVnd, newIdempotencyKey } from '@/shared/lib'
import { Button, ConfirmDialog, FileUpload, FormField, Input, Textarea } from '@/shared/ui'

/**
 * B-09 — chủ sân xác nhận đã hoàn tiền (POST /owner/refunds/{id}/completions + Idempotency-Key):
 * số tiền phải bằng số cần hoàn, kèm thời điểm, mã tham chiếu chuyển khoản, chứng từ (tùy chọn).
 */
export function CompleteRefundButton({ refund }: { refund: RefundListItem }) {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [amount, setAmount] = useState(String(refund.amountDue))
  const [refundedAt, setRefundedAt] = useState(() => dayjs().format('YYYY-MM-DDTHH:mm'))
  const [reference, setReference] = useState('')
  const [note, setNote] = useState('')
  const [proof, setProof] = useState<UploadedFile[]>([])
  const key = useRef(newIdempotencyKey())

  const complete = useMutation({
    mutationFn: () =>
      refundApi.ownerComplete(
        refund.id,
        {
          refundedAmount: Number(amount),
          refundedAt: dayjs(refundedAt).toISOString(),
          transferReference: reference.trim(),
          proofFileId: proof[0]?.id ?? null,
          note: note.trim() || undefined,
        },
        key.current,
      ),
    onSuccess: () => {
      toast.success('Đã xác nhận hoàn tiền. Chờ thành viên xác nhận đã nhận.')
      setOpen(false)
      key.current = newIdempotencyKey()
    },
    onError: (error) =>
      toast.error(
        error instanceof ApiError && error.is('REFUND_AMOUNT_MISMATCH')
          ? `Số tiền phải đúng ${formatVnd(refund.amountDue)}.`
          : errorMessage(error),
      ),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: refundQueries.ownerAll() }),
  })

  if (refund.status !== 'PENDING') return null
  const mismatch = Number(amount) !== refund.amountDue

  return (
    <>
      <Button size="sm" onClick={() => setOpen(true)}>
        Xác nhận đã hoàn
      </Button>
      <ConfirmDialog
        open={open}
        onOpenChange={setOpen}
        title={`Hoàn tiền đơn ${refund.bookingCode}`}
        description={`Chuyển ${formatVnd(refund.amountDue)} cho ${refund.member.fullName} rồi nhập thông tin giao dịch.`}
        confirmLabel="Xác nhận đã hoàn"
        pending={complete.isPending}
        confirmDisabled={mismatch || !reference.trim() || !refundedAt}
        onConfirm={() => complete.mutate()}
      >
        <div className="space-y-4">
          <FormField
            label="Số tiền đã hoàn (đồng)"
            htmlFor="refund-amount"
            required
            error={mismatch && amount ? `Phải đúng ${formatVnd(refund.amountDue)}` : undefined}
          >
            <Input
              id="refund-amount"
              inputMode="numeric"
              value={amount}
              onChange={(event) => setAmount(event.target.value.replace(/\D/g, ''))}
            />
          </FormField>
          <div className="grid gap-4 sm:grid-cols-2">
            <FormField label="Thời điểm chuyển" htmlFor="refund-at" required>
              <Input
                id="refund-at"
                type="datetime-local"
                value={refundedAt}
                onChange={(event) => setRefundedAt(event.target.value)}
              />
            </FormField>
            <FormField label="Mã giao dịch" htmlFor="refund-ref" required>
              <Input
                id="refund-ref"
                value={reference}
                onChange={(event) => setReference(event.target.value)}
              />
            </FormField>
          </div>
          <FormField label="Chứng từ (không bắt buộc)">
            <FileUpload purpose="REFUND_PROOF" kind="document" value={proof} onChange={setProof} />
          </FormField>
          <FormField label="Ghi chú" htmlFor="refund-note">
            <Textarea
              id="refund-note"
              rows={2}
              value={note}
              onChange={(event) => setNote(event.target.value)}
            />
          </FormField>
        </div>
      </ConfirmDialog>
    </>
  )
}
