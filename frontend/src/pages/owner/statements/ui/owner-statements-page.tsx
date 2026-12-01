import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ReceiptText } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { statisticsApi, statisticsQueries, type CommissionStatement } from '@/entities/revenue'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { errorMessage } from '@/shared/api'
import { dayjs, formatDate, formatDateTime, formatVnd } from '@/shared/lib'
import {
  Badge,
  Button,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  FormField,
  Input,
  PageHeader,
  Skeleton,
} from '@/shared/ui'

const STATUS_LABEL: Record<CommissionStatement['status'], string> = {
  ISSUED: 'Chờ nộp phí',
  REMITTED: 'Đã nộp, chờ đối soát',
  CONFIRMED: 'Đã đối soát',
}

function RemitButton({ statement }: { statement: CommissionStatement }) {
  const queryClient = useQueryClient()
  const [open, setOpen] = useState(false)
  const [reference, setReference] = useState('')
  const [remittedAt, setRemittedAt] = useState(() => dayjs().format('YYYY-MM-DDTHH:mm'))
  const remit = useMutation({
    mutationFn: () =>
      statisticsApi.remit(statement.id, {
        amount: statement.commissionAmount,
        remittedAt: dayjs(remittedAt).toISOString(),
        transferReference: reference.trim(),
      }),
    onSuccess: () => {
      toast.success('Đã ghi nhận nộp phí.')
      setOpen(false)
      void queryClient.invalidateQueries({ queryKey: statisticsQueries.statements().queryKey })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })
  return (
    <>
      <Button size="sm" onClick={() => setOpen(true)}>
        Ghi nhận đã nộp
      </Button>
      <ConfirmDialog
        open={open}
        onOpenChange={setOpen}
        title={`Nộp phí tháng ${statement.month}`}
        description={`Chuyển ${formatVnd(statement.commissionAmount)} cho DatSan rồi nhập mã giao dịch.`}
        confirmLabel="Ghi nhận"
        pending={remit.isPending}
        confirmDisabled={!reference.trim()}
        onConfirm={() => remit.mutate()}
      >
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField label="Thời điểm chuyển" htmlFor="remit-at">
            <Input
              id="remit-at"
              type="datetime-local"
              value={remittedAt}
              onChange={(event) => setRemittedAt(event.target.value)}
            />
          </FormField>
          <FormField label="Mã giao dịch" htmlFor="remit-ref" required>
            <Input id="remit-ref" value={reference} onChange={(event) => setReference(event.target.value)} />
          </FormField>
        </div>
      </ConfirmDialog>
    </>
  )
}

/** UC-16 (nên có) — sao kê và nộp phí tháng (`/owner/commission-statements`). */
export function OwnerStatementsPage() {
  const { data, isPending, isError, refetch } = useQuery(statisticsQueries.statements())
  return (
    <OwnerVenueGuard>
      {() => (
        <div className="max-w-4xl space-y-6">
          <PageHeader
            title="Sao kê và nộp phí"
            description="Hoa hồng 30% tiền thực nhận của đơn đã chơi hoặc vắng mặt, tổng hợp theo tháng."
          />
          {isError ? (
            <ErrorState onRetry={() => void refetch()} />
          ) : isPending ? (
            <Skeleton className="h-40 w-full" />
          ) : data.length === 0 ? (
            <EmptyState icon={ReceiptText} title="Chưa có sao kê" />
          ) : (
            <ul className="space-y-2">
              {data.map((statement) => (
                <li
                  key={statement.id}
                  className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center"
                >
                  <div className="flex-1 space-y-1">
                    <p className="flex flex-wrap items-center gap-2 font-semibold">
                      Tháng {dayjs(`${statement.month}-01`).format('MM/YYYY')}
                      <Badge variant={statement.status === 'ISSUED' ? 'outline' : 'secondary'}>
                        {STATUS_LABEL[statement.status]}
                      </Badge>
                    </p>
                    <p className="text-sm text-muted-foreground">
                      Thực nhận {formatVnd(statement.totalReceived)} · Phí phải nộp{' '}
                      <strong className="text-foreground">{formatVnd(statement.commissionAmount)}</strong> ·
                      Hạn {formatDate(statement.dueAt)}
                    </p>
                    {statement.remittance && (
                      <p className="text-sm text-muted-foreground">
                        Đã nộp {formatVnd(statement.remittance.amount)} lúc{' '}
                        {formatDateTime(statement.remittance.remittedAt)} ·{' '}
                        {statement.remittance.transferReference}
                      </p>
                    )}
                  </div>
                  {statement.status === 'ISSUED' && <RemitButton statement={statement} />}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </OwnerVenueGuard>
  )
}
