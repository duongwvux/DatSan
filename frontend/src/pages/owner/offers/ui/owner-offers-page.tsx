import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { courtQueries } from '@/entities/court'
import { ContentStatusBadge, offerApi, offerQueries } from '@/entities/offer'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { ApiError, errorMessage, type UploadedFile } from '@/shared/api'
import { dayjs, formatDate } from '@/shared/lib'
import {
  Button,
  ConfirmDialog,
  ErrorState,
  FileUpload,
  FormField,
  Input,
  PageHeader,
  Skeleton,
  Textarea,
} from '@/shared/ui'

function DiscountDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (open: boolean) => void }) {
  const queryClient = useQueryClient()
  const { data: courts } = useQuery(courtQueries.ownerList())
  const [code, setCode] = useState('')
  const [courtIds, setCourtIds] = useState<string[]>([])
  const [validFrom, setValidFrom] = useState(() => dayjs().format('YYYY-MM-DD'))
  const [validTo, setValidTo] = useState(() => dayjs().add(30, 'day').format('YYYY-MM-DD'))
  const [percent, setPercent] = useState('10')
  const [error, setError] = useState<string | null>(null)
  const create = useMutation({
    mutationFn: () =>
      offerApi.createDiscountCode({
        code: code.trim().toUpperCase(),
        courtIds,
        validFrom,
        validTo,
        percentOff: Number(percent),
      }),
    onSuccess: () => {
      toast.success('Đã gửi mã giảm giá chờ quản trị viên duyệt.')
      void queryClient.invalidateQueries({ queryKey: offerQueries.ownerAll() })
      onOpenChange(false)
      setCode('')
    },
    onError: (err) =>
      setError(
        err instanceof ApiError && err.fieldErrors[0] ? err.fieldErrors[0].message : errorMessage(err),
      ),
  })
  const invalid =
    !/^[A-Z0-9]{3,20}$/i.test(code.trim()) ||
    courtIds.length === 0 ||
    validFrom > validTo ||
    !(Number(percent) >= 1 && Number(percent) <= 100)
  return (
    <ConfirmDialog
      open={open}
      onOpenChange={(value) => {
        setError(null)
        onOpenChange(value)
      }}
      title="Tạo mã giảm giá"
      description="Mã chỉ áp dụng được sau khi quản trị viên duyệt. Mỗi thành viên dùng mã một lần."
      confirmLabel="Gửi duyệt"
      pending={create.isPending}
      confirmDisabled={invalid}
      onConfirm={() => create.mutate()}
    >
      <div className="space-y-4">
        <div className="grid gap-4 sm:grid-cols-2">
          <FormField label="Mã" htmlFor="dc-code" required hint="3–20 chữ hoặc số">
            <Input
              id="dc-code"
              className="uppercase"
              value={code}
              onChange={(event) => setCode(event.target.value)}
            />
          </FormField>
          <FormField label="Giảm (%)" htmlFor="dc-percent" required>
            <Input
              id="dc-percent"
              inputMode="numeric"
              value={percent}
              onChange={(event) => setPercent(event.target.value.replace(/\D/g, ''))}
            />
          </FormField>
          <FormField label="Từ ngày" htmlFor="dc-from">
            <Input
              id="dc-from"
              type="date"
              value={validFrom}
              onChange={(event) => setValidFrom(event.target.value)}
            />
          </FormField>
          <FormField label="Đến ngày" htmlFor="dc-to">
            <Input
              id="dc-to"
              type="date"
              value={validTo}
              onChange={(event) => setValidTo(event.target.value)}
            />
          </FormField>
        </div>
        <fieldset className="space-y-2">
          <legend className="text-sm font-medium">Sân áp dụng</legend>
          <div className="flex flex-wrap gap-2">
            {courts?.map((court) => (
              <label key={court.id} className="flex items-center gap-1.5 rounded-md border px-2 py-1 text-sm">
                <input
                  type="checkbox"
                  checked={courtIds.includes(court.id)}
                  onChange={(event) =>
                    setCourtIds(
                      event.target.checked
                        ? [...courtIds, court.id]
                        : courtIds.filter((id) => id !== court.id),
                    )
                  }
                />
                {court.name}
              </label>
            ))}
          </div>
        </fieldset>
        {error && <p className="text-sm text-destructive">{error}</p>}
      </div>
    </ConfirmDialog>
  )
}

function AnnouncementDialog({
  open,
  onOpenChange,
}: {
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const queryClient = useQueryClient()
  const [title, setTitle] = useState('')
  const [content, setContent] = useState('')
  const [images, setImages] = useState<UploadedFile[]>([])
  const create = useMutation({
    mutationFn: () =>
      offerApi.createAnnouncement({
        title: title.trim(),
        content: content.trim(),
        imageUploadIds: images.map((img) => img.id),
      }),
    onSuccess: () => {
      toast.success('Đã gửi thông báo chờ duyệt.')
      void queryClient.invalidateQueries({ queryKey: offerQueries.ownerAll() })
      onOpenChange(false)
      setTitle('')
      setContent('')
      setImages([])
    },
    onError: (error) => toast.error(errorMessage(error)),
  })
  return (
    <ConfirmDialog
      open={open}
      onOpenChange={onOpenChange}
      title="Đăng thông báo / khuyến mãi"
      description="Được duyệt sẽ hiển thị trên trang Nổi bật và trang sân trong 3 tháng."
      confirmLabel="Gửi duyệt"
      pending={create.isPending}
      confirmDisabled={!title.trim() || !content.trim()}
      onConfirm={() => create.mutate()}
    >
      <div className="space-y-4">
        <FormField label="Tiêu đề" htmlFor="an-title" required>
          <Input
            id="an-title"
            maxLength={200}
            value={title}
            onChange={(event) => setTitle(event.target.value)}
          />
        </FormField>
        <FormField label="Nội dung" htmlFor="an-content" required>
          <Textarea
            id="an-content"
            rows={4}
            value={content}
            onChange={(event) => setContent(event.target.value)}
          />
        </FormField>
        <FormField label="Ảnh">
          <FileUpload
            purpose="ANNOUNCEMENT_IMAGE"
            kind="image"
            value={images}
            onChange={setImages}
            maxFiles={3}
            label="Thêm ảnh"
          />
        </FormField>
      </div>
    </ConfirmDialog>
  )
}

/** UC-14 (nên có) — mã giảm giá và thông báo của chủ sân, chờ quản trị viên duyệt. */
export function OwnerOffersPage() {
  const codes = useQuery(offerQueries.ownerDiscountCodes())
  const announcements = useQuery(offerQueries.ownerAnnouncements())
  const [codeOpen, setCodeOpen] = useState(false)
  const [announcementOpen, setAnnouncementOpen] = useState(false)

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="max-w-4xl space-y-8">
          <PageHeader title="Ưu đãi và thông báo" />

          <section className="space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold">Mã giảm giá</h2>
              <Button size="sm" onClick={() => setCodeOpen(true)}>
                <Plus /> Tạo mã
              </Button>
            </div>
            {codes.isError ? (
              <ErrorState onRetry={() => void codes.refetch()} />
            ) : codes.isPending ? (
              <Skeleton className="h-24 w-full" />
            ) : codes.data.length === 0 ? (
              <p className="text-sm text-muted-foreground">Chưa có mã giảm giá.</p>
            ) : (
              <ul className="space-y-2">
                {codes.data.map((code) => (
                  <li key={code.id} className="space-y-1 rounded-md border bg-card p-4 text-sm">
                    <p className="flex flex-wrap items-center gap-2">
                      <span className="text-base font-semibold tabular">{code.code}</span>
                      <span>−{code.percentOff}%</span>
                      <ContentStatusBadge status={code.status} />
                    </p>
                    <p className="text-muted-foreground">
                      {formatDate(code.validFrom)} – {formatDate(code.validTo)} · {code.courtNames.join(', ')}
                    </p>
                    {code.rejectionReason && (
                      <p className="text-destructive">Lý do từ chối: {code.rejectionReason}</p>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold">Thông báo</h2>
              <Button size="sm" onClick={() => setAnnouncementOpen(true)}>
                <Plus /> Đăng thông báo
              </Button>
            </div>
            {announcements.isError ? (
              <ErrorState onRetry={() => void announcements.refetch()} />
            ) : announcements.isPending ? (
              <Skeleton className="h-24 w-full" />
            ) : announcements.data.length === 0 ? (
              <p className="text-sm text-muted-foreground">Chưa có thông báo.</p>
            ) : (
              <ul className="space-y-2">
                {announcements.data.map((item) => (
                  <li key={item.id} className="space-y-1 rounded-md border bg-card p-4 text-sm">
                    <p className="flex flex-wrap items-center gap-2 text-base font-semibold">
                      {item.title} <ContentStatusBadge status={item.status} />
                    </p>
                    <p className="whitespace-pre-line text-muted-foreground">{item.content}</p>
                    {item.visibleUntil && (
                      <p className="text-xs text-muted-foreground">
                        Hiển thị đến {formatDate(item.visibleUntil)}
                      </p>
                    )}
                    {item.rejectionReason && (
                      <p className="text-destructive">Lý do từ chối: {item.rejectionReason}</p>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </section>

          <DiscountDialog open={codeOpen} onOpenChange={setCodeOpen} />
          <AnnouncementDialog open={announcementOpen} onOpenChange={setAnnouncementOpen} />
        </div>
      )}
    </OwnerVenueGuard>
  )
}
