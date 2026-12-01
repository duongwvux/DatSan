import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Pencil, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import {
  PRICE_RULE_KIND_LABEL,
  courtQueries,
  ownerCourtApi,
  type Court,
  type PriceRule,
  type PriceRuleKind,
  type PriceRuleRequest,
} from '@/entities/court'
import { DAY_OF_WEEK_LABEL, venueQueries } from '@/entities/venue'
import { OwnerVenueGuard } from '@/widgets/owner-venue-guard'
import { ApiError, errorMessage } from '@/shared/api'
import { businessDateTime, dayjs, formatDate, formatDateTime, formatVnd, minutesOf } from '@/shared/lib'
import {
  Button,
  ConfirmDialog,
  EmptyState,
  ErrorState,
  FormField,
  Input,
  Label,
  NativeSelect,
  PageHeader,
  Skeleton,
  Textarea,
} from '@/shared/ui'

const KINDS: PriceRuleKind[] = ['DEFAULT', 'WEEKDAY', 'HOLIDAY']

function ruleScope(rule: PriceRule) {
  if (rule.kind === 'WEEKDAY') return (rule.daysOfWeek ?? []).map((day) => DAY_OF_WEEK_LABEL[day]).join(', ')
  if (rule.kind === 'HOLIDAY') return rule.date ? formatDate(rule.date) : ''
  return 'Mọi ngày'
}

function PriceRuleDialog({
  courtId,
  rule,
  open,
  onOpenChange,
}: {
  courtId: string
  rule?: PriceRule
  open: boolean
  onOpenChange: (open: boolean) => void
}) {
  const queryClient = useQueryClient()
  const [kind, setKind] = useState<PriceRuleKind>(rule?.kind ?? 'DEFAULT')
  const [days, setDays] = useState<number[]>(rule?.daysOfWeek ?? [6, 7])
  const [date, setDate] = useState(rule?.date ?? '')
  const [startTime, setStartTime] = useState(rule?.startTime ?? '06:00')
  const [endTime, setEndTime] = useState(rule?.endTime ?? '17:00')
  const [price, setPrice] = useState(rule ? String(rule.pricePerHour) : '')
  const [conflict, setConflict] = useState<string | null>(null)

  const body: PriceRuleRequest = {
    kind,
    daysOfWeek: kind === 'WEEKDAY' ? days : null,
    date: kind === 'HOLIDAY' ? date : null,
    startTime,
    endTime,
    pricePerHour: Number(price),
  }
  const invalid =
    !price ||
    Number(price) <= 0 ||
    minutesOf(startTime) >= minutesOf(endTime === '00:00' ? '24:00' : endTime) ||
    (kind === 'WEEKDAY' && days.length === 0) ||
    (kind === 'HOLIDAY' && !date)

  const save = useMutation({
    mutationFn: () =>
      rule ? ownerCourtApi.updatePriceRule(rule.id, body) : ownerCourtApi.createPriceRule(courtId, body),
    onSuccess: () => {
      toast.success('Đã lưu khoảng giá.')
      void queryClient.invalidateQueries({ queryKey: courtQueries.priceRules(courtId).queryKey })
      void queryClient.invalidateQueries({ queryKey: venueQueries.all() })
      onOpenChange(false)
    },
    onError: (error) =>
      setConflict(
        error instanceof ApiError && error.is('PRICE_RULE_CONFLICT')
          ? 'Khoảng giá này chồng lấn với một khoảng cùng loại đã có. Hãy đổi khung giờ hoặc sửa khoảng cũ.'
          : errorMessage(error),
      ),
  })

  return (
    <ConfirmDialog
      open={open}
      onOpenChange={(value) => {
        setConflict(null)
        onOpenChange(value)
      }}
      title={rule ? 'Sửa khoảng giá' : 'Thêm khoảng giá'}
      description="Thứ tự ưu tiên: ngày lễ > theo thứ > mặc định. Cùng loại không được chồng khung giờ."
      confirmLabel="Lưu"
      pending={save.isPending}
      confirmDisabled={invalid}
      onConfirm={() => {
        setConflict(null)
        save.mutate()
      }}
    >
      <div className="space-y-4">
        <FormField label="Loại giá" htmlFor="rule-kind">
          <NativeSelect
            id="rule-kind"
            value={kind}
            onChange={(event) => setKind(event.target.value as PriceRuleKind)}
          >
            {KINDS.map((item) => (
              <option key={item} value={item}>
                {PRICE_RULE_KIND_LABEL[item]}
              </option>
            ))}
          </NativeSelect>
        </FormField>
        {kind === 'WEEKDAY' && (
          <fieldset className="space-y-2">
            <legend className="text-sm font-medium">Áp dụng các thứ</legend>
            <div className="flex flex-wrap gap-2">
              {[1, 2, 3, 4, 5, 6, 7].map((day) => (
                <label key={day} className="flex items-center gap-1.5 rounded-md border px-2 py-1 text-sm">
                  <input
                    type="checkbox"
                    checked={days.includes(day)}
                    onChange={(event) =>
                      setDays(
                        event.target.checked ? [...days, day].sort() : days.filter((item) => item !== day),
                      )
                    }
                  />
                  {DAY_OF_WEEK_LABEL[day]}
                </label>
              ))}
            </div>
          </fieldset>
        )}
        {kind === 'HOLIDAY' && (
          <FormField label="Ngày lễ" htmlFor="rule-date" required>
            <Input
              id="rule-date"
              type="date"
              value={date}
              onChange={(event) => setDate(event.target.value)}
            />
          </FormField>
        )}
        <div className="grid grid-cols-2 gap-4">
          <FormField label="Từ giờ" htmlFor="rule-start">
            <Input
              id="rule-start"
              type="time"
              step={1800}
              value={startTime}
              onChange={(event) => setStartTime(event.target.value)}
            />
          </FormField>
          <FormField label="Đến giờ" htmlFor="rule-end">
            <Input
              id="rule-end"
              type="time"
              step={1800}
              value={endTime}
              onChange={(event) => setEndTime(event.target.value)}
            />
          </FormField>
        </div>
        <FormField label="Giá mỗi giờ (đồng)" htmlFor="rule-price" required>
          <Input
            id="rule-price"
            inputMode="numeric"
            value={price}
            onChange={(event) => setPrice(event.target.value.replace(/\D/g, ''))}
          />
        </FormField>
        {conflict && <p className="text-sm text-destructive">{conflict}</p>}
      </div>
    </ConfirmDialog>
  )
}

function PriceRules({ court }: { court: Court }) {
  const queryClient = useQueryClient()
  const { data, isPending, isError, refetch } = useQuery(courtQueries.priceRules(court.id))
  const [editing, setEditing] = useState<PriceRule | 'new' | null>(null)
  const [deleting, setDeleting] = useState<PriceRule | null>(null)
  const remove = useMutation({
    mutationFn: (ruleId: string) => ownerCourtApi.deletePriceRule(ruleId),
    onSuccess: () => {
      toast.success('Đã xóa khoảng giá.')
      setDeleting(null)
      void queryClient.invalidateQueries({ queryKey: courtQueries.priceRules(court.id).queryKey })
    },
    onError: (error) => toast.error(errorMessage(error)),
  })

  return (
    <section className="space-y-3" aria-labelledby="rules-title">
      <div className="flex items-center justify-between gap-2">
        <h2 id="rules-title" className="text-lg font-semibold">
          Bảng giá {court.name}
        </h2>
        <Button size="sm" onClick={() => setEditing('new')}>
          <Plus /> Thêm khoảng giá
        </Button>
      </div>
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <Skeleton className="h-32 w-full" />
      ) : data.length === 0 ? (
        <EmptyState title="Chưa có giá" description="Thêm ít nhất một khoảng giá mặc định." />
      ) : (
        <div className="overflow-x-auto rounded-md border">
          <table className="w-full text-sm">
            <thead className="bg-muted/50 text-left">
              <tr>
                <th className="px-3 py-2 font-medium">Loại</th>
                <th className="px-3 py-2 font-medium">Áp dụng</th>
                <th className="px-3 py-2 font-medium">Khung giờ</th>
                <th className="px-3 py-2 text-right font-medium">Giá / giờ</th>
                <th className="px-3 py-2">
                  <span className="sr-only">Thao tác</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {[...data]
                .sort(
                  (a, b) =>
                    KINDS.indexOf(a.kind) - KINDS.indexOf(b.kind) || a.startTime.localeCompare(b.startTime),
                )
                .map((rule) => (
                  <tr key={rule.id} className="border-t">
                    <td className="px-3 py-2">{PRICE_RULE_KIND_LABEL[rule.kind]}</td>
                    <td className="px-3 py-2">{ruleScope(rule)}</td>
                    <td className="px-3 py-2 tabular">
                      {rule.startTime}–{rule.endTime}
                    </td>
                    <td className="px-3 py-2 text-right font-medium tabular">
                      {formatVnd(rule.pricePerHour)}
                    </td>
                    <td className="px-3 py-2">
                      <div className="flex justify-end gap-1">
                        <Button
                          size="icon-sm"
                          variant="ghost"
                          aria-label="Sửa"
                          onClick={() => setEditing(rule)}
                        >
                          <Pencil />
                        </Button>
                        <Button
                          size="icon-sm"
                          variant="ghost"
                          aria-label="Xóa"
                          onClick={() => setDeleting(rule)}
                        >
                          <Trash2 />
                        </Button>
                      </div>
                    </td>
                  </tr>
                ))}
            </tbody>
          </table>
        </div>
      )}
      {editing && (
        <PriceRuleDialog
          key={editing === 'new' ? 'new' : editing.id}
          courtId={court.id}
          rule={editing === 'new' ? undefined : editing}
          open
          onOpenChange={(open) => !open && setEditing(null)}
        />
      )}
      <ConfirmDialog
        open={!!deleting}
        onOpenChange={(open) => !open && setDeleting(null)}
        title="Xóa khoảng giá?"
        description="Đơn đã tạo giữ nguyên giá cũ. Đơn mới sẽ tính theo bảng giá còn lại."
        confirmLabel="Xóa"
        destructive
        pending={remove.isPending}
        onConfirm={() => deleting && remove.mutate(deleting.id)}
      />
    </section>
  )
}

function Blocks({ court }: { court: Court }) {
  const queryClient = useQueryClient()
  const { data, isPending, isError, refetch } = useQuery(courtQueries.blocks(court.id))
  const [adding, setAdding] = useState(false)
  const [date, setDate] = useState(() => dayjs().add(1, 'day').format('YYYY-MM-DD'))
  const [from, setFrom] = useState('06:00')
  const [to, setTo] = useState('09:00')
  const [reason, setReason] = useState('')
  const [error, setError] = useState<string | null>(null)
  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: courtQueries.blocks(court.id).queryKey })
    void queryClient.invalidateQueries({ queryKey: courtQueries.availabilityAll() })
  }
  const create = useMutation({
    mutationFn: () =>
      ownerCourtApi.createBlock(court.id, {
        startAt: businessDateTime(date, minutesOf(from)),
        endAt: businessDateTime(date, minutesOf(to)),
        reason: reason.trim(),
      }),
    onSuccess: () => {
      toast.success('Đã khóa lịch.')
      setAdding(false)
      setReason('')
      invalidate()
    },
    onError: (err) =>
      setError(
        err instanceof ApiError && err.is('BLOCK_CONFLICTS_BOOKING')
          ? `${err.message} Hãy xử lý các đơn này trước (hủy kèm hoàn tiền) rồi mới khóa lịch.`
          : errorMessage(err),
      ),
  })
  const remove = useMutation({
    mutationFn: ownerCourtApi.deleteBlock,
    onSuccess: () => {
      toast.success('Đã mở lại lịch.')
      invalidate()
    },
    onError: (err) => toast.error(errorMessage(err)),
  })

  return (
    <section className="space-y-3" aria-labelledby="blocks-title">
      <div className="flex items-center justify-between gap-2">
        <h2 id="blocks-title" className="text-lg font-semibold">
          Khóa lịch {court.name}
        </h2>
        <Button size="sm" variant="outline" onClick={() => setAdding(true)}>
          <Plus /> Khóa khoảng giờ
        </Button>
      </div>
      {isError ? (
        <ErrorState onRetry={() => void refetch()} />
      ) : isPending ? (
        <Skeleton className="h-20 w-full" />
      ) : data.length === 0 ? (
        <p className="text-sm text-muted-foreground">Không có khoảng bảo trì nào sắp tới.</p>
      ) : (
        <ul className="space-y-2">
          {data.map((block) => (
            <li key={block.id} className="flex items-center gap-3 rounded-md border bg-card p-3 text-sm">
              <div className="flex-1">
                <p className="font-medium">
                  {formatDateTime(block.startAt)} → {formatDateTime(block.endAt)}
                </p>
                <p className="text-muted-foreground">{block.reason}</p>
              </div>
              <Button
                size="sm"
                variant="ghost"
                onClick={() => remove.mutate(block.id)}
                disabled={remove.isPending}
              >
                <Trash2 /> Mở lại
              </Button>
            </li>
          ))}
        </ul>
      )}
      <ConfirmDialog
        open={adding}
        onOpenChange={(open) => {
          setAdding(open)
          setError(null)
        }}
        title={`Khóa lịch ${court.name}`}
        description="Không khóa được lên khung giờ đang có đơn giữ chỗ, đã thanh toán hoặc đã xác nhận."
        confirmLabel="Khóa lịch"
        pending={create.isPending}
        confirmDisabled={!reason.trim() || minutesOf(from) >= minutesOf(to === '00:00' ? '24:00' : to)}
        onConfirm={() => {
          setError(null)
          create.mutate()
        }}
      >
        <div className="space-y-4">
          <FormField label="Ngày" htmlFor="block-date">
            <Input
              id="block-date"
              type="date"
              value={date}
              min={dayjs().format('YYYY-MM-DD')}
              onChange={(event) => setDate(event.target.value)}
            />
          </FormField>
          <div className="grid grid-cols-2 gap-4">
            <FormField label="Từ" htmlFor="block-from">
              <Input
                id="block-from"
                type="time"
                step={1800}
                value={from}
                onChange={(event) => setFrom(event.target.value)}
              />
            </FormField>
            <FormField label="Đến" htmlFor="block-to">
              <Input
                id="block-to"
                type="time"
                step={1800}
                value={to}
                onChange={(event) => setTo(event.target.value)}
              />
            </FormField>
          </div>
          <FormField label="Lý do" htmlFor="block-reason" required>
            <Textarea
              id="block-reason"
              rows={2}
              value={reason}
              onChange={(event) => setReason(event.target.value)}
              placeholder="Bảo trì, thay thảm…"
            />
          </FormField>
          {error && <p className="text-sm text-destructive">{error}</p>}
        </div>
      </ConfirmDialog>
    </section>
  )
}

/** UC-11 — bảng giá (Q10) và khóa lịch theo sân con. */
export function OwnerPricingPage() {
  const { data: courts, isPending, isError, refetch } = useQuery(courtQueries.ownerList())
  const [courtId, setCourtId] = useState<string | null>(null)
  const court = courts?.find((item) => item.id === courtId) ?? courts?.[0]

  return (
    <OwnerVenueGuard>
      {() => (
        <div className="max-w-4xl space-y-6">
          <PageHeader title="Bảng giá và khóa lịch" />
          {isError ? (
            <ErrorState onRetry={() => void refetch()} />
          ) : isPending ? (
            <Skeleton className="h-40 w-full" />
          ) : !court ? (
            <EmptyState title="Chưa có sân con" description="Thêm sân con trước khi đặt giá." />
          ) : (
            <>
              <div className="max-w-xs space-y-2">
                <Label htmlFor="pricing-court">Sân con</Label>
                <NativeSelect
                  id="pricing-court"
                  value={court.id}
                  onChange={(event) => setCourtId(event.target.value)}
                >
                  {courts.map((item) => (
                    <option key={item.id} value={item.id}>
                      {item.name} · {item.sportName}
                    </option>
                  ))}
                </NativeSelect>
              </div>
              <PriceRules key={`rules-${court.id}`} court={court} />
              <Blocks key={`blocks-${court.id}`} court={court} />
            </>
          )}
        </div>
      )}
    </OwnerVenueGuard>
  )
}
