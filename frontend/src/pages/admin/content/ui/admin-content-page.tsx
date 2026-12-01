import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { toast } from 'sonner'
import {
  CONTENT_STATUS_LABEL,
  ContentStatusBadge,
  offerApi,
  offerQueries,
  type ContentStatus,
} from '@/entities/offer'
import { errorMessage } from '@/shared/api'
import { formatDate } from '@/shared/lib'
import {
  Button,
  ConfirmDialog,
  ErrorState,
  FormField,
  PageHeader,
  Skeleton,
  Tabs,
  TabsList,
  TabsTrigger,
  Textarea,
} from '@/shared/ui'

type Target = { kind: 'code' | 'announcement'; id: string; label: string; decision: 'APPROVED' | 'REJECTED' }

/** UC-19 (nên có) — duyệt mã giảm giá và thông báo của chủ sân. */
export function AdminContentPage() {
  const queryClient = useQueryClient()
  const [status, setStatus] = useState<ContentStatus>('PENDING')
  const codes = useQuery(offerQueries.adminDiscountCodes(status))
  const announcements = useQuery(offerQueries.adminAnnouncements(status))
  const [target, setTarget] = useState<Target | null>(null)
  const [reason, setReason] = useState('')

  const decide = useMutation({
    mutationFn: async () => {
      const body =
        target!.decision === 'REJECTED'
          ? { decision: target!.decision, reason: reason.trim() }
          : { decision: target!.decision }
      if (target!.kind === 'code') await offerApi.decideDiscountCode(target!.id, body)
      else await offerApi.decideAnnouncement(target!.id, body)
    },
    onSuccess: () => {
      toast.success(target!.decision === 'APPROVED' ? 'Đã duyệt.' : 'Đã từ chối.')
      setTarget(null)
      setReason('')
      void queryClient.invalidateQueries({ queryKey: offerQueries.adminAll() })
      void queryClient.invalidateQueries({ queryKey: ['announcements'] })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  const actions = (kind: Target['kind'], id: string, label: string) =>
    status === 'PENDING' && (
      <div className="flex gap-2">
        <Button size="sm" onClick={() => setTarget({ kind, id, label, decision: 'APPROVED' })}>
          Duyệt
        </Button>
        <Button
          size="sm"
          variant="outline"
          onClick={() => setTarget({ kind, id, label, decision: 'REJECTED' })}
        >
          Từ chối
        </Button>
      </div>
    )

  return (
    <div className="max-w-4xl space-y-6">
      <PageHeader title="Duyệt ưu đãi và thông báo" />
      <Tabs value={status} onValueChange={(value) => setStatus(value as ContentStatus)}>
        <TabsList>
          {(Object.keys(CONTENT_STATUS_LABEL) as ContentStatus[]).map((item) => (
            <TabsTrigger key={item} value={item} className="px-3">
              {CONTENT_STATUS_LABEL[item]}
            </TabsTrigger>
          ))}
        </TabsList>
      </Tabs>

      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Mã giảm giá</h2>
        {codes.isError ? (
          <ErrorState onRetry={() => void codes.refetch()} />
        ) : codes.isPending ? (
          <Skeleton className="h-24 w-full" />
        ) : codes.data.length === 0 ? (
          <p className="text-sm text-muted-foreground">Không có mã nào.</p>
        ) : (
          <ul className="space-y-2">
            {codes.data.map((code) => (
              <li
                key={code.id}
                className="flex flex-col gap-3 rounded-md border bg-card p-4 text-sm sm:flex-row sm:items-center"
              >
                <div className="flex-1 space-y-1">
                  <p className="flex flex-wrap items-center gap-2">
                    <span className="text-base font-semibold tabular">{code.code}</span> −{code.percentOff}%
                    <ContentStatusBadge status={code.status} />
                  </p>
                  <p className="text-muted-foreground">
                    {code.venueName} · {formatDate(code.validFrom)} – {formatDate(code.validTo)} ·{' '}
                    {code.courtNames.join(', ')}
                  </p>
                </div>
                {actions('code', code.id, code.code)}
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="space-y-3">
        <h2 className="text-lg font-semibold">Thông báo</h2>
        {announcements.isError ? (
          <ErrorState onRetry={() => void announcements.refetch()} />
        ) : announcements.isPending ? (
          <Skeleton className="h-24 w-full" />
        ) : announcements.data.length === 0 ? (
          <p className="text-sm text-muted-foreground">Không có thông báo nào.</p>
        ) : (
          <ul className="space-y-2">
            {announcements.data.map((item) => (
              <li
                key={item.id}
                className="flex flex-col gap-3 rounded-md border bg-card p-4 text-sm sm:flex-row sm:items-start"
              >
                {item.imageUrls[0] && (
                  <img src={item.imageUrls[0]} alt="" className="h-20 w-32 rounded-md object-cover" />
                )}
                <div className="flex-1 space-y-1">
                  <p className="text-base font-semibold">{item.title}</p>
                  <p className="text-muted-foreground">{item.venueName}</p>
                  <p className="whitespace-pre-line">{item.content}</p>
                </div>
                {actions('announcement', item.id, item.title)}
              </li>
            ))}
          </ul>
        )}
      </section>

      <ConfirmDialog
        open={!!target}
        onOpenChange={(open) => !open && setTarget(null)}
        title={`${target?.decision === 'APPROVED' ? 'Duyệt' : 'Từ chối'} "${target?.label ?? ''}"?`}
        confirmLabel={target?.decision === 'APPROVED' ? 'Duyệt' : 'Từ chối'}
        destructive={target?.decision === 'REJECTED'}
        pending={decide.isPending}
        confirmDisabled={target?.decision === 'REJECTED' && !reason.trim()}
        onConfirm={() => decide.mutate()}
      >
        {target?.decision === 'REJECTED' && (
          <FormField label="Lý do" htmlFor="content-reason" required>
            <Textarea
              id="content-reason"
              rows={3}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
            />
          </FormField>
        )}
      </ConfirmDialog>
    </div>
  )
}
