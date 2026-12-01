import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Clock, Eye, EyeOff, Pencil, Plus } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { courtQueries, ownerCourtApi, type Court, type CourtOpeningHour } from '@/entities/court'
import { sportQueries } from '@/entities/sport'
import { DAY_OF_WEEK_LABEL, venueQueries } from '@/entities/venue'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { errorMessage } from '@/shared/api'
import {
  Badge,
  Button,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  FormField,
  Input,
  NativeSelect,
  PageHeader,
  Skeleton,
} from '@/shared/ui'

function useInvalidate() {
  const queryClient = useQueryClient()
  return () => {
    void queryClient.invalidateQueries({ queryKey: courtQueries.ownerAll() })
    void queryClient.invalidateQueries({ queryKey: venueQueries.all() })
    void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
  }
}

function CourtDialog({
  court,
  open,
  onOpenChange,
}: {
  court?: Court
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const invalidate = useInvalidate()
  const { data: sports } = useQuery(sportQueries.list())
  const [name, setName] = useState(court?.name ?? '')
  const [sportId, setSportId] = useState(court?.sportId ?? '')
  const save = useMutation({
    mutationFn: () =>
      court
        ? ownerCourtApi.update(court.id, { name: name.trim(), sportId })
        : ownerCourtApi.create({ name: name.trim(), sportId }),
    onSuccess: () => {
      toast.success(court ? 'Đã lưu sân con.' : 'Đã thêm sân con. Hãy kiểm tra giờ mở cửa và bảng giá.')
      invalidate()
      onOpenChange(false)
      if (!court) {
        setName('')
        setSportId('')
      }
    },
    onError: (error) => toast.error(errorMessage(error)),
  })
  return (
    <ConfirmDialog
      open={open}
      onOpenChange={onOpenChange}
      title={court ? `Sửa ${court.name}` : 'Thêm sân con'}
      confirmLabel={court ? 'Lưu' : 'Thêm'}
      pending={save.isPending}
      confirmDisabled={!name.trim() || !sportId}
      onConfirm={() => save.mutate()}
    >
      <div className="space-y-4">
        <FormField label="Tên sân con" htmlFor="court-name" required>
          <Input
            id="court-name"
            value={name}
            onChange={(event) => setName(event.target.value)}
            placeholder="Sân 5"
          />
        </FormField>
        <FormField label="Môn" htmlFor="court-sport" required>
          <NativeSelect id="court-sport" value={sportId} onChange={(event) => setSportId(event.target.value)}>
            <option value="" disabled>
              Chọn môn
            </option>
            {sports?.map((sport) => (
              <option key={sport.id} value={sport.id}>
                {sport.name}
              </option>
            ))}
          </NativeSelect>
        </FormField>
      </div>
    </ConfirmDialog>
  )
}

function OpeningHoursDialog({
  court,
  open,
  onOpenChange,
}: {
  court: Court
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const invalidate = useInvalidate()
  const [hours, setHours] = useState<CourtOpeningHour[]>(() =>
    [1, 2, 3, 4, 5, 6, 7].map(
      (day) =>
        court.openingHours.find((item) => item.dayOfWeek === day) ?? {
          dayOfWeek: day,
          openTime: '06:00',
          closeTime: '22:00',
          closed: false,
        },
    ),
  )
  const invalid = hours.some((item) => !item.closed && item.openTime >= item.closeTime)
  const save = useMutation({
    mutationFn: () => ownerCourtApi.setOpeningHours(court.id, hours),
    onSuccess: () => {
      toast.success('Đã lưu giờ mở cửa.')
      invalidate()
      onOpenChange(false)
    },
    onError: (error) => toast.error(errorMessage(error)),
  })
  const patch = (day: number, value: Partial<CourtOpeningHour>) =>
    setHours((current) => current.map((item) => (item.dayOfWeek === day ? { ...item, ...value } : item)))

  return (
    <ConfirmDialog
      open={open}
      onOpenChange={onOpenChange}
      title={`Giờ mở cửa ${court.name}`}
      description="Giờ theo bước 30 phút. Ngoài giờ mở cửa khách không đặt được."
      confirmLabel="Lưu giờ mở cửa"
      pending={save.isPending}
      confirmDisabled={invalid}
      onConfirm={() => save.mutate()}
    >
      <div className="space-y-2">
        {hours.map((item) => (
          <div
            key={item.dayOfWeek}
            className="grid grid-cols-[5.5rem_1fr_1fr_auto] items-center gap-2 text-sm"
          >
            <span>{DAY_OF_WEEK_LABEL[item.dayOfWeek]}</span>
            <Input
              type="time"
              step={1800}
              aria-label={`Mở cửa ${DAY_OF_WEEK_LABEL[item.dayOfWeek]}`}
              value={item.openTime}
              disabled={item.closed}
              onChange={(event) => patch(item.dayOfWeek, { openTime: event.target.value })}
            />
            <Input
              type="time"
              step={1800}
              aria-label={`Đóng cửa ${DAY_OF_WEEK_LABEL[item.dayOfWeek]}`}
              value={item.closeTime}
              disabled={item.closed}
              onChange={(event) => patch(item.dayOfWeek, { closeTime: event.target.value })}
            />
            <label className="flex items-center gap-1.5">
              <input
                type="checkbox"
                checked={item.closed}
                onChange={(event) => patch(item.dayOfWeek, { closed: event.target.checked })}
              />
              Nghỉ
            </label>
          </div>
        ))}
        {invalid && <p className="text-sm text-destructive">Giờ mở cửa phải trước giờ đóng cửa.</p>}
      </div>
    </ConfirmDialog>
  )
}

function CourtRow({ court }: { court: Court }) {
  const invalidate = useInvalidate()
  const [editing, setEditing] = useState(false)
  const [hoursOpen, setHoursOpen] = useState(false)
  const toggle = useMutation({
    mutationFn: () => ownerCourtApi.update(court.id, { hidden: !court.hidden }),
    onSuccess: () => {
      toast.success(
        court.hidden ? 'Đã hiện lại sân con.' : 'Đã ẩn sân con. Khách không đặt được sân này nữa.',
      )
      invalidate()
    },
    onError: (error) => toast.error(errorMessage(error)),
  })
  const summary = court.openingHours
    .filter((item) => !item.closed)
    .map((item) => `${item.openTime}–${item.closeTime}`)
  const uniform = new Set(summary).size === 1 && summary.length === 7

  return (
    <li className="flex flex-col gap-3 rounded-md border bg-card p-4 sm:flex-row sm:items-center">
      <div className="min-w-0 flex-1">
        <p className="flex flex-wrap items-center gap-2 font-medium">
          {court.name}
          <Badge variant="secondary">{court.sportName}</Badge>
          {court.hidden && <Badge variant="outline">Đang ẩn</Badge>}
        </p>
        <p className="text-sm text-muted-foreground">
          {uniform ? `Mở ${summary[0]} hằng ngày` : `Giờ mở cửa khác nhau theo thứ`}
        </p>
      </div>
      <div className="flex flex-wrap gap-2">
        <Button size="sm" variant="outline" onClick={() => setHoursOpen(true)}>
          <Clock /> Giờ mở cửa
        </Button>
        <Button size="sm" variant="outline" onClick={() => setEditing(true)}>
          <Pencil /> Sửa
        </Button>
        <Button size="sm" variant="ghost" onClick={() => toggle.mutate()} disabled={toggle.isPending}>
          {court.hidden ? <Eye /> : <EyeOff />}
          {court.hidden ? 'Hiện' : 'Ẩn'}
        </Button>
      </div>
      <CourtDialog court={court} open={editing} onOpenChange={setEditing} />
      {hoursOpen && <OpeningHoursDialog court={court} open={hoursOpen} onOpenChange={setHoursOpen} />}
    </li>
  )
}

/** UC-10 — sân con: thêm, sửa, ẩn/hiện; giờ mở cửa theo thứ. */
export function OwnerCourtsPage() {
  const [adding, setAdding] = useState(false)
  const { data, isPending, isError, refetch } = useQuery(courtQueries.ownerList())

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="max-w-4xl space-y-6">
          <PageHeader
            title="Sân con"
            description="Mỗi đơn đặt gắn với đúng một sân con."
            actions={
              <Button onClick={() => setAdding(true)}>
                <Plus /> Thêm sân con
              </Button>
            }
          />
          {isError ? (
            <ErrorState onRetry={() => void refetch()} />
          ) : isPending ? (
            <Skeleton className="h-40 w-full" />
          ) : data.length === 0 ? (
            <EmptyState title="Chưa có sân con" description="Thêm sân con đầu tiên để khách đặt được." />
          ) : (
            <ul className="space-y-2">
              {data.map((court) => (
                <CourtRow key={court.id} court={court} />
              ))}
            </ul>
          )}
          <CourtDialog open={adding} onOpenChange={setAdding} />
        </div>
      )}
    </OwnerVenueGuard>
  )
}
