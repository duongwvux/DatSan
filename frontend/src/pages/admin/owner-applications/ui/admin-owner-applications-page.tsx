import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ExternalLink, FileCheck2, Loader2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import {
  ApplicationStatusBadge,
  OWNER_APPLICATION_STATUS_LABEL,
  OWNER_DOCUMENT_LABEL,
  ownerApplicationApi,
  ownerApplicationQueries,
  type AdminOwnerApplication,
  type OwnerApplicationStatus,
} from '@/entities/owner-application'
import { errorMessage } from '@/shared/api'
import { formatDate, formatDateTime, formatVnd } from '@/shared/lib'
import {
  Button,
  DetailList,
  Dialog,
  DialogContent,
  DialogHeader,
  DialogTitle,
  EmptyState,
  ErrorState,
  FormField,
  PageHeader,
  Pagination,
  Skeleton,
  Tabs,
  TabsList,
  TabsTrigger,
  Textarea,
} from '@/shared/ui'

const STATUSES: OwnerApplicationStatus[] = ['PENDING', 'APPROVED', 'REJECTED']

function ApplicationDetail({ id, onClose }: { id: string; onClose: () => void }) {
  const queryClient = useQueryClient()
  const { data, isPending, isError, refetch } = useQuery(ownerApplicationQueries.adminDetail(id))
  const [rejecting, setRejecting] = useState(false)
  const [reason, setReason] = useState('')
  const decide = useMutation({
    mutationFn: (decision: 'APPROVED' | 'REJECTED') =>
      ownerApplicationApi.decide(
        id,
        decision === 'REJECTED' ? { decision, reason: reason.trim() } : { decision },
      ),
    onSuccess: (_data, decision) => {
      toast.success(
        decision === 'APPROVED' ? 'Đã duyệt hồ sơ. Tài khoản được cấp vai trò chủ sân.' : 'Đã từ chối hồ sơ.',
      )
      void queryClient.invalidateQueries({ queryKey: ownerApplicationQueries.adminAll() })
      onClose()
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  if (isPending) return <Skeleton className="h-80 w-full" />
  if (isError) return <ErrorState onRetry={() => void refetch()} />
  const d = data.detail

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center gap-2">
        <ApplicationStatusBadge status={data.status} />
        <span className="text-sm text-muted-foreground">Nộp lúc {formatDateTime(data.submittedAt)}</span>
      </div>
      <section className="space-y-2">
        <h3 className="font-semibold">Người nộp</h3>
        <DetailList
          items={[
            ['Họ tên', `${data.applicant.fullName} (${data.applicant.accountCode})`],
            ['Email', data.applicant.email],
            ['Ngày sinh', formatDate(d.dateOfBirth)],
            ['CCCD', `${d.nationalId} · cấp ${formatDate(d.nationalIdIssueDate)}`],
            ['Thường trú', d.permanentAddress],
            ['Điện thoại', d.phone],
            ['Nhận tiền', `${d.bankName} · ${d.bankAccountNumber} · ${d.bankAccountHolder}`],
          ]}
        />
      </section>
      <section className="space-y-2">
        <h3 className="font-semibold">Hộ kinh doanh</h3>
        <DetailList
          items={[
            ['Tên', d.businessName],
            ['Trụ sở', d.registeredAddress],
            ['Ngành nghề', d.businessSector],
            ['Vốn', formatVnd(d.businessCapital)],
            ['Lao động', `${d.employeeCount} người`],
            ['Chủ thể', d.establishmentSubject],
          ]}
        />
      </section>
      <section className="space-y-2">
        <h3 className="font-semibold">Cơ sở dự kiến</h3>
        <DetailList
          items={[
            ['Tên', d.proposedVenueName],
            ['Địa chỉ', d.proposedVenueAddress],
            ['Loại hình', d.sportNames.join(', ')],
            ['Quy mô', `${d.proposedCourtCount} sân · ${d.proposedAreaM2} m²`],
            ['Hoạt động', d.openingHours],
            ['Tiện ích', d.facilityDescription || 'Không ghi'],
          ]}
        />
      </section>
      <section className="space-y-2">
        <h3 className="font-semibold">Giấy tờ</h3>
        {data.documents.length === 0 ? (
          <p className="text-sm text-muted-foreground">Không có giấy tờ đính kèm.</p>
        ) : (
          <ul className="space-y-1 text-sm">
            {data.documents.map((doc) => (
              <li key={doc.type} className="flex items-center justify-between gap-2 rounded-md border p-2">
                <span>
                  {OWNER_DOCUMENT_LABEL[doc.type]}
                  <span className="block text-xs text-muted-foreground">{doc.fileName}</span>
                </span>
                <Button asChild size="sm" variant="outline">
                  <a href={doc.url} target="_blank" rel="noreferrer">
                    <ExternalLink /> Xem
                  </a>
                </Button>
              </li>
            ))}
          </ul>
        )}
      </section>
      {data.rejectionReason && (
        <p className="text-sm text-destructive">Lý do từ chối: {data.rejectionReason}</p>
      )}

      {data.status === 'PENDING' &&
        (rejecting ? (
          <div className="space-y-3">
            <FormField label="Lý do từ chối" htmlFor="reject-reason" required>
              <Textarea
                id="reject-reason"
                rows={3}
                maxLength={500}
                value={reason}
                onChange={(event) => setReason(event.target.value)}
              />
            </FormField>
            <div className="flex gap-2">
              <Button variant="ghost" onClick={() => setRejecting(false)}>
                Thôi
              </Button>
              <Button
                variant="destructive"
                disabled={!reason.trim() || decide.isPending}
                onClick={() => decide.mutate('REJECTED')}
              >
                {decide.isPending && <Loader2 className="animate-spin" />}
                Xác nhận từ chối
              </Button>
            </div>
          </div>
        ) : (
          <div className="flex flex-wrap gap-2">
            <Button disabled={decide.isPending} onClick={() => decide.mutate('APPROVED')}>
              {decide.isPending && <Loader2 className="animate-spin" />}
              Chấp nhận
            </Button>
            <Button variant="outline" onClick={() => setRejecting(true)}>
              Từ chối
            </Button>
          </div>
        ))}
    </div>
  )
}

/** UC-17 — duyệt hồ sơ chủ sân theo trạng thái. */
export function AdminOwnerApplicationsPage() {
  const [status, setStatus] = useState<OwnerApplicationStatus>('PENDING')
  const [page, setPage] = useState(0)
  const [openId, setOpenId] = useState<string | null>(null)
  const { data, isPending, isError, refetch } = useQuery(
    ownerApplicationQueries.adminList({ status, page, size: 10 }),
  )

  return (
    <div className="max-w-4xl space-y-6">
      <PageHeader title="Duyệt hồ sơ chủ sân" />
      <Tabs
        value={status}
        onValueChange={(value) => {
          setStatus(value as OwnerApplicationStatus)
          setPage(0)
        }}
      >
        <TabsList>
          {STATUSES.map((item) => (
            <TabsTrigger key={item} value={item} className="px-3">
              {OWNER_APPLICATION_STATUS_LABEL[item]}
            </TabsTrigger>
          ))}
        </TabsList>
      </Tabs>
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <Skeleton className="h-40 w-full" />
      ) : data.items.length === 0 ? (
        <EmptyState icon={FileCheck2} title="Không có hồ sơ" />
      ) : (
        <>
          <ul className="space-y-2">
            {data.items.map((app: AdminOwnerApplication) => (
              <li
                key={app.id}
                className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center"
              >
                <div className="flex-1 space-y-1">
                  <p className="font-semibold">{app.proposedVenueName}</p>
                  <p className="text-sm text-muted-foreground">
                    {app.applicant.fullName} · {app.proposedVenueAddress} · nộp{' '}
                    {formatDateTime(app.submittedAt)}
                  </p>
                </div>
                <Button size="sm" variant="outline" onClick={() => setOpenId(app.id)}>
                  Xem hồ sơ
                </Button>
              </li>
            ))}
          </ul>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />
        </>
      )}
      <Dialog open={!!openId} onOpenChange={(open) => !open && setOpenId(null)}>
        <DialogContent className="max-h-[90dvh] overflow-y-auto sm:max-w-2xl">
          <DialogHeader>
            <DialogTitle>Hồ sơ chủ sân</DialogTitle>
          </DialogHeader>
          {openId && <ApplicationDetail id={openId} onClose={() => setOpenId(null)} />}
        </DialogContent>
      </Dialog>
    </div>
  )
}
