import { useQuery } from '@tanstack/react-query'
import { HandCoins } from 'lucide-react'
import { useState } from 'react'
import {
  REFUND_REASON_LABEL,
  REFUND_STATUS_LABEL,
  RefundStatusBadge,
  refundQueries,
  type RefundStatus,
} from '@/entities/refund'
import { CompleteRefundButton } from '@/features/complete-refund'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { formatDateTime, formatDurationLong, formatVnd, secondsUntil } from '@/shared/lib'
import { EmptyState, ErrorState, Label, NativeSelect, PageHeader, Pagination, Skeleton } from '@/shared/ui'

/** B-09 — khoản cần hoàn (GET /owner/refunds?status=) kèm hạn `dueAt`, xác nhận đã hoàn. */
export function OwnerRefundsPage() {
  const [status, setStatus] = useState<RefundStatus | ''>('PENDING')
  const [page, setPage] = useState(0)
  const { data, isPending, isError, refetch } = useQuery(
    refundQueries.ownerList({ status: status || undefined, page }),
  )

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="max-w-4xl space-y-6">
          <PageHeader
            title="Hoàn tiền"
            description="Chuyển hoàn 100% cho thành viên trước hạn, sau đó xác nhận tại đây. Quá hạn, quản trị viên sẽ xử lý."
          />
          <div className="max-w-xs space-y-2">
            <Label htmlFor="refund-status">Trạng thái</Label>
            <NativeSelect
              id="refund-status"
              value={status}
              onChange={(event) => {
                setStatus(event.target.value as RefundStatus | '')
                setPage(0)
              }}
            >
              <option value="">Tất cả</option>
              {(Object.keys(REFUND_STATUS_LABEL) as RefundStatus[]).map((item) => (
                <option key={item} value={item}>
                  {REFUND_STATUS_LABEL[item]}
                </option>
              ))}
            </NativeSelect>
          </div>
          {isError ? (
            <ErrorState onRetry={() => void refetch()} />
          ) : isPending ? (
            <Skeleton className="h-40 w-full" />
          ) : data.items.length === 0 ? (
            <EmptyState icon={HandCoins} title="Không có khoản hoàn nào" />
          ) : (
            <>
              <ul className="space-y-2">
                {data.items.map((refund) => {
                  const left = secondsUntil(refund.dueAt)
                  return (
                    <li
                      key={refund.id}
                      className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center"
                    >
                      <div className="min-w-0 flex-1 space-y-1">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-semibold tabular">{formatVnd(refund.amountDue)}</span>
                          <RefundStatusBadge refund={refund} />
                          <span className="text-sm text-muted-foreground">
                            {REFUND_REASON_LABEL[refund.reason]}
                          </span>
                        </div>
                        <p className="text-sm">
                          Đơn {refund.bookingCode} · {refund.courtName} · {refund.member.fullName} (
                          {refund.member.accountCode}){refund.member.phone && ` · ${refund.member.phone}`}
                        </p>
                        {refund.status === 'PENDING' ? (
                          <p
                            className={
                              left < 3 * 3600
                                ? 'text-sm font-medium text-destructive'
                                : 'text-sm text-muted-foreground'
                            }
                          >
                            Hạn hoàn {formatDateTime(refund.dueAt)}
                            {left > 0 ? ` (còn ${formatDurationLong(left)})` : ' — đã quá hạn'}
                          </p>
                        ) : (
                          <p className="text-sm text-muted-foreground">
                            Đã hoàn lúc {refund.refundedAt ? formatDateTime(refund.refundedAt) : ''}
                            {refund.transferReference && ` · ${refund.transferReference}`}
                            {refund.status === 'OWNER_CONFIRMED' && ' · chờ thành viên xác nhận'}
                          </p>
                        )}
                      </div>
                      <CompleteRefundButton refund={refund} />
                    </li>
                  )
                })}
              </ul>
              <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
            </>
          )}
        </div>
      )}
    </OwnerVenueGuard>
  )
}
