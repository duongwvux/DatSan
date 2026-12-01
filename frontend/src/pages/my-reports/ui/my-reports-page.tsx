import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { FileWarning, Loader2 } from 'lucide-react'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { bookingQueries } from '@/entities/booking'
import { reportApi, reportQueries } from '@/entities/report'
import { errorMessage, type UploadedFile } from '@/shared/api'
import { formatDateTime } from '@/shared/lib'
import {
  Badge,
  Button,
  Card,
  CardContent,
  CardHeader,
  CardTitle,
  EmptyState,
  ErrorState,
  FileUpload,
  FormAlert,
  FormField,
  Input,
  NativeSelect,
  PageHeader,
  Skeleton,
  Textarea,
} from '@/shared/ui'

const schema = z.object({
  title: z.string().trim().min(1, 'Vui lòng nhập tiêu đề').max(200, 'Tiêu đề tối đa 200 ký tự'),
  content: z.string().trim().min(1, 'Vui lòng nhập nội dung').max(5000, 'Nội dung tối đa 5000 ký tự'),
  relatedBookingId: z.string(),
})
type Values = z.input<typeof schema>

/** UC-09 (nên có) — gửi báo cáo / khiếu nại và xem báo cáo của mình. */
export function MyReportsPage() {
  const queryClient = useQueryClient()
  const [files, setFiles] = useState<UploadedFile[]>([])
  const reports = useQuery(reportQueries.mine())
  const played = useQuery(bookingQueries.list('played', 0))
  const cancelled = useQuery(bookingQueries.list('cancelled', 0))
  const bookings = [...(played.data?.items ?? []), ...(cancelled.data?.items ?? [])]
  const form = useForm<Values>({
    resolver: zodResolver(schema),
    defaultValues: { title: '', content: '', relatedBookingId: '' },
  })
  const { errors } = form.formState

  const submit = useMutation({
    mutationFn: (values: Values) =>
      reportApi.create({
        title: values.title.trim(),
        content: values.content.trim(),
        relatedBookingId: values.relatedBookingId || null,
        attachmentUploadIds: files.map((file) => file.id),
      }),
    onSuccess: () => {
      toast.success('Đã gửi báo cáo. Quản trị viên sẽ xem xét và phản hồi.')
      form.reset()
      setFiles([])
      void queryClient.invalidateQueries({ queryKey: reportQueries.mine().queryKey })
    },
    onError: (error) => form.setError('root', { message: errorMessage(error) }),
  })

  return (
    <div className="container-page max-w-3xl space-y-8 py-8 sm:py-10">
      <PageHeader
        title="Báo cáo / khiếu nại"
        description="Gửi phản ánh về sân, đơn đặt hoặc thành viên khác."
      />

      <Card>
        <CardHeader>
          <CardTitle>Gửi báo cáo mới</CardTitle>
        </CardHeader>
        <CardContent>
          <form
            onSubmit={form.handleSubmit((values) => submit.mutate(values))}
            className="space-y-4"
            noValidate
          >
            <FormField label="Tiêu đề" htmlFor="report-title" error={errors.title?.message} required>
              <Input id="report-title" {...form.register('title')} />
            </FormField>
            <FormField label="Đơn liên quan" htmlFor="report-booking">
              <NativeSelect id="report-booking" {...form.register('relatedBookingId')}>
                <option value="">Không gắn với đơn nào</option>
                {bookings.map((booking) => (
                  <option key={booking.id} value={booking.id}>
                    {booking.bookingCode} — {booking.place.venueName}
                  </option>
                ))}
              </NativeSelect>
            </FormField>
            <FormField label="Nội dung" htmlFor="report-content" error={errors.content?.message} required>
              <Textarea id="report-content" rows={5} maxLength={5000} {...form.register('content')} />
            </FormField>
            <FormField label="Bằng chứng (ảnh hoặc PDF)">
              <FileUpload
                purpose="REPORT_EVIDENCE"
                kind="document"
                value={files}
                onChange={setFiles}
                maxFiles={5}
                label="Đính kèm tệp"
              />
            </FormField>
            {errors.root && <FormAlert>{errors.root.message}</FormAlert>}
            <Button type="submit" disabled={submit.isPending}>
              {submit.isPending && <Loader2 className="animate-spin" />}
              Gửi báo cáo
            </Button>
          </form>
        </CardContent>
      </Card>

      <section className="space-y-4">
        <h2 className="text-xl font-semibold">Báo cáo đã gửi</h2>
        {reports.isPending ? (
          <Skeleton className="h-24 w-full" />
        ) : reports.isError ? (
          <ErrorState onRetry={() => void reports.refetch()} />
        ) : reports.data.length === 0 ? (
          <EmptyState icon={FileWarning} title="Bạn chưa gửi báo cáo nào" />
        ) : (
          <ul className="space-y-3">
            {reports.data.map((report) => (
              <li key={report.id} className="space-y-2 rounded-md border bg-card p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="font-semibold">{report.title}</p>
                  <Badge variant={report.status === 'RESOLVED' ? 'secondary' : 'outline'}>
                    {report.status === 'RESOLVED' ? 'Đã xử lý' : 'Đang xem xét'}
                  </Badge>
                </div>
                <p className="text-xs text-muted-foreground">
                  {formatDateTime(report.createdAt)}
                  {report.relatedBookingCode && ` · Đơn ${report.relatedBookingCode}`}
                </p>
                <p className="text-sm whitespace-pre-line">{report.content}</p>
                {report.resolution && (
                  <p className="rounded-md bg-muted p-3 text-sm">
                    <strong>Phản hồi:</strong> {report.resolution.note}
                  </p>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  )
}
