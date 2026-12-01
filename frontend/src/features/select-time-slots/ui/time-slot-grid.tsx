import { useQueries, useQueryClient } from '@tanstack/react-query'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import {
  SELECTION_ERROR_MESSAGE,
  SLOT_VIEW,
  SlotLegend,
  courtQueries,
  nextSelection,
  validateSelection,
  type AvailabilityEvent,
  type SlotRange,
} from '@/entities/court'
import { useTopic } from '@/shared/realtime'
import { cn, dayjs, formatTime } from '@/shared/lib'
import { Button, ErrorState, Skeleton } from '@/shared/ui'
import { buildGrid, type GridRow } from '../model/build-grid'

export interface SlotSelection {
  courtId: string
  courtName: string
  startAt: string
  endAt: string
}

function RealtimeCourt({ courtId, date }: { courtId: string; date: string }) {
  const queryClient = useQueryClient()
  const refetch = () =>
    void queryClient.invalidateQueries({ queryKey: courtQueries.availability(courtId, date).queryKey })
  // Q09: chỉ người đã đăng nhập mới đăng ký kênh lịch; component này chỉ được render khi đã đăng nhập.
  useTopic<AvailabilityEvent>(`/topic/courts/${courtId}/availability/${date}`, refetch, refetch)
  return null
}

/**
 * Lưới "sân con × khung 30 phút" theo ngày (GET /courts/{id}/availability?date=) — UC-05 bước chọn giờ.
 * Cập nhật realtime qua STOMP; kết nối lại thì tải lại qua REST.
 */
export function TimeSlotGrid({
  courts,
  date,
  onDateChange,
  selection,
  onSelectionChange,
  maxDays = 30,
}: {
  courts: Array<{ id: string; name: string }>
  date: string
  onDateChange: (date: string) => void
  selection: SlotSelection | null
  onSelectionChange: (selection: SlotSelection | null) => void
  maxDays?: number
}) {
  const results = useQueries({ queries: courts.map((court) => courtQueries.availability(court.id, date)) })
  const isPending = results.some((result) => result.isPending)
  const isError = results.some((result) => result.isError)
  const [range, setRange] = useState<SlotRange | null>(null)
  const [error, setError] = useState<string | null>(null)

  const version = results.map((result) => result.dataUpdatedAt).join(',')
  const grid = useMemo(
    () =>
      buildGrid(
        courts,
        results.map((result) => result.data),
      ),
    // `version` đổi mỗi khi một sân có dữ liệu mới (kể cả do realtime).
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [courts, version],
  )

  // Lịch thay đổi (realtime) làm vùng đang chọn không còn trống → bỏ chọn và báo tại chỗ.
  useEffect(() => {
    if (!range) return
    const row = grid.rows.find((item) => item.courtId === range.courtId)
    const stillFree = row?.cells.slice(range.start, range.end + 1).every((cell) => cell.selectable)
    if (!stillFree) {
      setRange(null)
      onSelectionChange(null)
      setError('Khung giờ bạn chọn vừa có người đặt hoặc bị khóa. Vui lòng chọn khung khác.')
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [grid])

  // Nơi dùng bỏ chọn (ví dụ "Chọn lại giờ") → xóa vùng đang tô. Giữ vùng chọn sai để người dùng thấy lỗi.
  useEffect(() => {
    if (!selection && range && !error) setRange(null)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [selection])

  const today = dayjs().format('YYYY-MM-DD')
  const minDate = today
  const maxDate = dayjs().add(maxDays, 'day').format('YYYY-MM-DD')

  const changeDate = (next: string) => {
    if (next < minDate || next > maxDate) return
    setRange(null)
    setError(null)
    onSelectionChange(null)
    onDateChange(next)
  }

  const pick = (row: GridRow, index: number) => {
    const next = nextSelection(range, row.courtId, index, row.cells)
    setRange(next)
    if (!next) {
      setError(null)
      onSelectionChange(null)
      return
    }
    const problem = validateSelection(row.cells, next)
    setError(problem ? SELECTION_ERROR_MESSAGE[problem] : null)
    onSelectionChange(
      problem
        ? null
        : {
            courtId: row.courtId,
            courtName: row.courtName,
            startAt: row.cells[next.start]!.startAt,
            endAt: row.cells[next.end]!.endAt,
          },
    )
  }

  return (
    <div className="space-y-4">
      {courts.map((court) => (
        <RealtimeCourt key={court.id} courtId={court.id} date={date} />
      ))}

      <div className="flex flex-wrap items-center gap-2">
        <Button
          variant="outline"
          size="icon"
          aria-label="Ngày trước"
          disabled={date <= minDate}
          onClick={() => changeDate(dayjs(date).subtract(1, 'day').format('YYYY-MM-DD'))}
        >
          <ChevronLeft />
        </Button>
        <input
          type="date"
          value={date}
          min={minDate}
          max={maxDate}
          onChange={(event) => changeDate(event.target.value)}
          aria-label="Ngày chơi"
          className="h-9 rounded-md border border-input bg-transparent px-3 text-sm"
        />
        <Button
          variant="outline"
          size="icon"
          aria-label="Ngày sau"
          disabled={date >= maxDate}
          onClick={() => changeDate(dayjs(date).add(1, 'day').format('YYYY-MM-DD'))}
        >
          <ChevronRight />
        </Button>
        <span className="text-sm text-muted-foreground">{dayjs(date).format('dddd, DD/MM/YYYY')}</span>
      </div>

      {isError ? (
        <ErrorState
          title="Không tải được lịch sân"
          onRetry={() => results.forEach((result) => void result.refetch())}
        />
      ) : isPending ? (
        <div className="space-y-2" aria-busy>
          {courts.map((court) => (
            <Skeleton key={court.id} className="h-10 w-full" />
          ))}
        </div>
      ) : grid.times.length === 0 ? (
        <p className="rounded-md border border-dashed p-6 text-center text-sm text-muted-foreground">
          Sân không mở cửa ngày này. Hãy chọn ngày khác.
        </p>
      ) : (
        <div className="overflow-x-auto pb-2">
          <div
            role="grid"
            aria-label={`Lịch trống ngày ${dayjs(date).format('DD/MM/YYYY')}`}
            className="grid gap-1 text-[0.8125rem]"
            style={{ gridTemplateColumns: `5.5rem repeat(${grid.times.length}, minmax(2.25rem, 1fr))` }}
          >
            <span />
            {grid.times.map((time, index) => (
              <span key={time} className="text-muted-foreground tabular" aria-hidden>
                {index % 2 === 0 ? formatTime(time) : ''}
              </span>
            ))}
            {grid.rows.map((row) => (
              <div key={row.courtId} role="row" className="contents">
                <span role="rowheader" className="self-center truncate pr-1 font-medium">
                  {row.courtName}
                </span>
                {row.cells.map((cell, index) => {
                  const selected =
                    range?.courtId === row.courtId && index >= range.start && index <= range.end
                  const label = `${row.courtName}, ${formatTime(cell.startAt)}–${formatTime(cell.endAt)}, ${
                    selected ? 'đang chọn' : SLOT_VIEW[cell.view].label.toLowerCase()
                  }`
                  return (
                    <button
                      key={cell.startAt}
                      type="button"
                      role="gridcell"
                      disabled={!cell.selectable}
                      aria-pressed={selected}
                      aria-label={label}
                      title={label}
                      onClick={() => pick(row, index)}
                      className={cn(
                        'h-10 rounded-[3px] transition-colors duration-150 disabled:cursor-not-allowed',
                        selected
                          ? 'bg-slot-selected ring-1 ring-foreground ring-inset'
                          : SLOT_VIEW[cell.view].className,
                        !selected && cell.selectable && 'hover:bg-ball/35',
                      )}
                    />
                  )
                })}
              </div>
            ))}
          </div>
        </div>
      )}

      <SlotLegend />
      {error && (
        <p role="alert" className="rounded-md bg-destructive/10 px-3 py-2 text-sm text-destructive">
          {error}
        </p>
      )}
    </div>
  )
}
