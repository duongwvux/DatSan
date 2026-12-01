import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Plus, UserX } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { blacklistApi, blacklistQueries, type BlacklistEntry } from '@/entities/blacklist'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { ApiError, errorMessage } from '@/shared/api'
import { formatDate, formatVnd } from '@/shared/lib'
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
  Textarea,
} from '@/shared/ui'

function AddDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const queryClient = useQueryClient()
  const [accountCode, setAccountCode] = useState('')
  const [bookingCode, setBookingCode] = useState('')
  const [debt, setDebt] = useState('')
  const [reason, setReason] = useState('')
  const [error, setError] = useState<string | null>(null)
  const add = useMutation({
    mutationFn: () =>
      blacklistApi.create({
        memberAccountCode: accountCode.trim().toUpperCase(),
        relatedBookingCode: bookingCode.trim().toUpperCase() || null,
        debtAmount: Number(debt || 0),
        reason: reason.trim(),
      }),
    onSuccess: () => {
      toast.success('Đã thêm vào danh sách đen. Đơn đang có của thành viên không bị hủy tự động.')
      void queryClient.invalidateQueries({ queryKey: blacklistQueries.all() })
      onOpenChange(false)
      setAccountCode('')
      setBookingCode('')
      setDebt('')
      setReason('')
    },
    onError: (err) =>
      setError(
        err instanceof ApiError && err.fieldErrors[0] ? err.fieldErrors[0].message : errorMessage(err),
      ),
  })
  return (
    <ConfirmDialog
      open={open}
      onOpenChange={(value) => {
        setError(null)
        onOpenChange(value)
      }}
      title="Thêm vào danh sách đen"
      description="Thành viên trong danh sách đen không tự đặt được sân tại địa điểm của bạn."
      confirmLabel="Thêm"
      pending={add.isPending}
      confirmDisabled={!accountCode.trim() || !reason.trim()}
      onConfirm={() => add.mutate()}
    >
      <div className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField label="Mã tài khoản thành viên" htmlFor="bl-account" required>
            <Input
              id="bl-account"
              placeholder="TK000123"
              value={accountCode}
              onChange={(event) => setAccountCode(event.target.value)}
            />
          </FormField>
          <FormField label="Mã đơn nợ" htmlFor="bl-booking">
            <Input
              id="bl-booking"
              value={bookingCode}
              onChange={(event) => setBookingCode(event.target.value)}
            />
          </FormField>
        </div>
        <FormField label="Số tiền nợ (đồng)" htmlFor="bl-debt">
          <Input
            id="bl-debt"
            inputMode="numeric"
            value={debt}
            onChange={(event) => setDebt(event.target.value.replace(/\D/g, ''))}
          />
        </FormField>
        <FormField label="Lý do" htmlFor="bl-reason" required>
          <Textarea
            id="bl-reason"
            rows={3}
            value={reason}
            onChange={(event) => setReason(event.target.value)}
          />
        </FormField>
        {error && <p className="text-sm text-destructive">{error}</p>}
      </div>
    </ConfirmDialog>
  )
}

/** UC-15 (nên có) — danh sách đen, gỡ mềm. */
export function OwnerBlacklistPage() {
  const queryClient = useQueryClient()
  const [showRemoved, setShowRemoved] = useState(false)
  const [adding, setAdding] = useState(false)
  const [removing, setRemoving] = useState<BlacklistEntry | null>(null)
  const { data, isPending, isError, refetch } = useQuery(blacklistQueries.list(showRemoved))
  const remove = useMutation({
    mutationFn: (id: string) => blacklistApi.remove(id),
    onSuccess: () => {
      toast.success('Đã gỡ khỏi danh sách đen.')
      setRemoving(null)
      void queryClient.invalidateQueries({ queryKey: blacklistQueries.all() })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="max-w-4xl space-y-6">
          <PageHeader
            title="Danh sách đen"
            actions={
              <Button onClick={() => setAdding(true)}>
                <Plus /> Thêm thành viên
              </Button>
            }
          />
          <label className="flex items-center gap-2 text-sm">
            <input
              type="checkbox"
              checked={showRemoved}
              onChange={(event) => setShowRemoved(event.target.checked)}
            />
            Hiện cả mục đã gỡ
          </label>
          {isError ? (
            <ErrorState onRetry={() => void refetch()} />
          ) : isPending ? (
            <Skeleton className="h-32 w-full" />
          ) : data.length === 0 ? (
            <EmptyState icon={UserX} title="Danh sách đen trống" />
          ) : (
            <ul className="space-y-2">
              {data.map((entry) => (
                <li
                  key={entry.id}
                  className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center"
                >
                  <div className="flex-1 space-y-1 text-sm">
                    <p className="flex flex-wrap items-center gap-2 text-base font-semibold">
                      {entry.member.fullName}
                      <span className="text-sm font-normal text-muted-foreground tabular">
                        {entry.member.accountCode}
                      </span>
                      {entry.removedAt && (
                        <Badge variant="outline">Đã gỡ {formatDate(entry.removedAt)}</Badge>
                      )}
                    </p>
                    <p>{entry.reason}</p>
                    <p className="text-muted-foreground">
                      {entry.relatedBookingCode && `Đơn nợ ${entry.relatedBookingCode} · `}
                      Nợ {formatVnd(entry.debtAmount)} · Thêm ngày {formatDate(entry.createdAt)}
                    </p>
                  </div>
                  {!entry.removedAt && (
                    <Button size="sm" variant="outline" onClick={() => setRemoving(entry)}>
                      Gỡ khỏi danh sách
                    </Button>
                  )}
                </li>
              ))}
            </ul>
          )}
          <AddDialog open={adding} onOpenChange={setAdding} />
          <ConfirmDialog
            open={!!removing}
            onOpenChange={(open) => !open && setRemoving(null)}
            title={`Gỡ ${removing?.member.fullName ?? ''} khỏi danh sách đen?`}
            description="Thành viên sẽ đặt được sân của bạn trở lại. Lịch sử vẫn được lưu."
            confirmLabel="Gỡ"
            pending={remove.isPending}
            onConfirm={() => removing && remove.mutate(removing.id)}
          />
        </div>
      )}
    </OwnerVenueGuard>
  )
}
