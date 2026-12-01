import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ShieldAlert } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import {
  REFUND_REASON_LABEL,
  RefundStatusBadge,
  refundApi,
  refundQueries,
  type RefundListItem,
} from '@/entities/refund'
import { errorMessage } from '@/shared/api'
import { formatDateTime, formatDurationLong, formatVnd, secondsUntil } from '@/shared/lib'
import {
  Button,
  ConfirmDialog,
  DetailList,
  EmptyState,
  ErrorState,
  FormField,
  PageHeader,
  Pagination,
  Skeleton,
  Textarea,
} from '@/shared/ui'

const PARTIES = [
  { value: 'OWNER', label: 'Đã liên hệ chủ sân' },
  { value: 'MEMBER', label: 'Đã liên hệ thành viên' },
] as const

/**
 * UC-20 / B-10 — hoàn tiền quá hạn (GET /admin/refunds?escalated=true): hạn xử lý 48 giờ, ghi kết quả xử lý.
 * Quản trị viên không xác nhận thay hai bên nên không chuyển đơn sang Đã hoàn tiền.
 */
export function AdminRefundsPage() {
  const queryClient = useQueryClient()
  const [page, setPage] = useState(0)
  const [target, setTarget] = useState<RefundListItem | null>(null)
  const [note, setNote] = useState('')
  const [parties, setParties] = useState<Array<'OWNER' | 'MEMBER'>>([])
  const { data, isPending, isError, refetch } = useQuery(refundQueries.adminList({ escalated: true, page }))

  const resolve = useMutation({
    mutationFn: () => refundApi.adminResolve(target!.id, { note: note.trim(), contactedParties: parties }),
    onSuccess: () => {
      toast.success('Đã ghi kết quả xử lý.')
      setTarget(null)
      setNote('')
      setParties([])
      void queryClient.invalidateQueries({ queryKey: refundQueries.adminAll() })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  return (
    <div className="max-w-4xl space-y-6">
      <PageHeader
        title="Hoàn tiền quá hạn"
        description="Các khoản chủ sân hoặc thành viên chưa xác nhận đúng hạn. Xử lý trong 48 giờ kể từ khi chuyển lên."
      />
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <Skeleton className="h-40 w-full" />
      ) : data.items.length === 0 ? (
        <EmptyState icon={ShieldAlert} title="Không có khoản hoàn quá hạn" />
      ) : (
        <>
          <ul className="space-y-2">
            {data.items.map((refund) => {
              const left = secondsUntil(refund.resolutionDueAt)
              return (
                <li key={refund.id} className="space-y-3 rounded-md border bg-card p-4">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-semibold tabular">{formatVnd(refund.amountDue)}</span>
                    <RefundStatusBadge refund={refund} />
                    <span className="text-sm text-muted-foreground">
                      {REFUND_REASON_LABEL[refund.reason]}
                    </span>
                  </div>
                  <DetailList
                    items={[
                      ['Đơn', `${refund.bookingCode} · ${refund.venueName} · ${refund.courtName}`],
                      [
                        'Thành viên',
                        `${refund.member.fullName} (${refund.member.accountCode})${refund.member.phone ? ` · ${refund.member.phone}` : ''}`,
                      ],
                      [
                        'Chủ sân',
                        `${refund.owner.fullName}${refund.owner.phone ? ` · ${refund.owner.phone}` : ''}`,
                      ],
                      ['Hạn hoàn ban đầu', formatDateTime(refund.dueAt)],
                      [
                        'Hạn xử lý',
                        refund.resolutionDueAt
                          ? `${formatDateTime(refund.resolutionDueAt)}${left > 0 ? ` (còn ${formatDurationLong(left)})` : ' — đã quá hạn'}`
                          : '',
                      ],
                    ]}
                  />
                  {refund.resolution ? (
                    <p className="rounded-md bg-muted p-3 text-sm">
                      <strong>Đã xử lý {formatDateTime(refund.resolution.resolvedAt)}:</strong>{' '}
                      {refund.resolution.note}
                    </p>
                  ) : (
                    <Button size="sm" onClick={() => setTarget(refund)}>
                      Ghi kết quả xử lý
                    </Button>
                  )}
                </li>
              )
            })}
          </ul>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
      <ConfirmDialog
        open={!!target}
        onOpenChange={(open) => !open && setTarget(null)}
        title={`Xử lý khoản hoàn đơn ${target?.bookingCode ?? ''}`}
        description="Ghi lại các bên đã liên hệ và kết quả. Việc này không tự đổi trạng thái đơn hay khoản hoàn."
        confirmLabel="Lưu kết quả"
        pending={resolve.isPending}
        confirmDisabled={!note.trim()}
        onConfirm={() => resolve.mutate()}
      >
        <div className="space-y-4">
          <div className="flex flex-wrap gap-3">
            {PARTIES.map((party) => (
              <label key={party.value} className="flex items-center gap-2 text-sm">
                <input
                  type="checkbox"
                  checked={parties.includes(party.value)}
                  onChange={(event) =>
                    setParties(
                      event.target.checked
                        ? [...parties, party.value]
                        : parties.filter((item) => item !== party.value),
                    )
                  }
                />
                {party.label}
              </label>
            ))}
          </div>
          <FormField label="Kết quả xử lý" htmlFor="resolution-note" required>
            <Textarea
              id="resolution-note"
              rows={4}
              value={note}
              onChange={(event) => setNote(event.target.value)}
            />
          </FormField>
        </div>
      </ConfirmDialog>
    </div>
  )
}
