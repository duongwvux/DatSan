import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { FileWarning, Paperclip } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { reportApi, reportQueries, type Report, type ReportStatus } from '@/entities/report'
import { errorMessage } from '@/shared/api'
import { formatDateTime } from '@/shared/lib'
import {
  Button,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  FormField,
  PageHeader,
  Skeleton,
  Tabs,
  TabsList,
  TabsTrigger,
  Textarea,
} from '@/shared/ui'

/** UC-20 phần báo cáo (nên có) — xem báo cáo và ghi kết quả xử lý. Báo cáo không tự đổi đơn hay hoàn tiền. */
export function AdminReportsPage() {
  const queryClient = useQueryClient()
  const [status, setStatus] = useState<ReportStatus>('OPEN')
  const { data, isPending, isError, refetch } = useQuery(reportQueries.adminList(status))
  const [target, setTarget] = useState<Report | null>(null)
  const [note, setNote] = useState('')
  const resolve = useMutation({
    mutationFn: () => reportApi.resolve(target!.id, note.trim()),
    onSuccess: () => {
      toast.success('Đã ghi kết quả xử lý.')
      setTarget(null)
      setNote('')
      void queryClient.invalidateQueries({ queryKey: reportQueries.adminAll() })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  return (
    <div className="max-w-4xl space-y-6">
      <PageHeader title="Báo cáo / khiếu nại" />
      <Tabs value={status} onValueChange={(value) => setStatus(value as ReportStatus)}>
        <TabsList>
          <TabsTrigger value="OPEN" className="px-3">
            Chưa xử lý
          </TabsTrigger>
          <TabsTrigger value="RESOLVED" className="px-3">
            Đã xử lý
          </TabsTrigger>
        </TabsList>
      </Tabs>
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <Skeleton className="h-40 w-full" />
      ) : data.length === 0 ? (
        <EmptyState icon={FileWarning} title="Không có báo cáo" />
      ) : (
        <ul className="space-y-2">
          {data.map((report) => (
            <li key={report.id} className="space-y-2 rounded-md border bg-card p-4 text-sm">
              <p className="text-base font-semibold">{report.title}</p>
              <p className="text-muted-foreground">
                {report.reporter && `${report.reporter.fullName} (${report.reporter.accountCode}) · `}
                {formatDateTime(report.createdAt)}
                {report.relatedBookingCode && ` · Đơn ${report.relatedBookingCode}`}
              </p>
              <p className="whitespace-pre-line">{report.content}</p>
              {report.attachments.length > 0 && (
                <ul className="flex flex-wrap gap-2">
                  {report.attachments.map((file, index) => (
                    <li key={index}>
                      {file.url ? (
                        <a
                          href={file.url}
                          target="_blank"
                          rel="noreferrer"
                          className="inline-flex items-center gap-1 underline underline-offset-2"
                        >
                          <Paperclip className="size-3.5" /> {file.fileName}
                        </a>
                      ) : (
                        <span className="inline-flex items-center gap-1">
                          <Paperclip className="size-3.5" /> {file.fileName}
                        </span>
                      )}
                    </li>
                  ))}
                </ul>
              )}
              {report.resolution ? (
                <p className="rounded-md bg-muted p-3">
                  <strong>Kết quả:</strong> {report.resolution.note}
                </p>
              ) : (
                <Button size="sm" onClick={() => setTarget(report)}>
                  Ghi kết quả xử lý
                </Button>
              )}
            </li>
          ))}
        </ul>
      )}
      <ConfirmDialog
        open={!!target}
        onOpenChange={(open) => !open && setTarget(null)}
        title={`Xử lý "${target?.title ?? ''}"`}
        description="Người gửi sẽ nhận thông báo kèm nội dung này."
        confirmLabel="Lưu kết quả"
        pending={resolve.isPending}
        confirmDisabled={!note.trim()}
        onConfirm={() => resolve.mutate()}
      >
        <FormField label="Kết quả xử lý" htmlFor="report-resolution" required>
          <Textarea
            id="report-resolution"
            rows={4}
            value={note}
            onChange={(event) => setNote(event.target.value)}
          />
        </FormField>
      </ConfirmDialog>
    </div>
  )
}
