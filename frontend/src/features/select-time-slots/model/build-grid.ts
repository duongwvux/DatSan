import type { CourtAvailability, SelectableSlot, SlotStatus, SlotView } from '@/entities/court'

export interface GridCell extends SelectableSlot {
  status: SlotStatus
  view: SlotView
}

export interface GridRow {
  courtId: string
  courtName: string
  cells: GridCell[]
}

/**
 * Ghép lịch trống của nhiều sân con thành lưới "sân × khung 30 phút" có cùng cột thời gian.
 * Ô thiếu dữ liệu coi như ngoài giờ mở cửa; ô đã qua giờ hiện tại hiển thị "Đã qua".
 */
export function buildGrid(
  courts: Array<{ id: string; name: string }>,
  availability: Array<CourtAvailability | undefined>,
  now: number = Date.now(),
): { times: string[]; rows: GridRow[] } {
  const timeSet = new Set<string>()
  const ends = new Map<string, string>()
  availability.forEach((day) =>
    day?.slots.forEach((slot) => {
      if (slot.status !== 'CLOSED') {
        timeSet.add(slot.startAt)
        ends.set(slot.startAt, slot.endAt)
      }
    }),
  )
  const times = [...timeSet].sort()

  const rows = courts.map((court, index) => {
    const byStart = new Map(availability[index]?.slots.map((slot) => [slot.startAt, slot]))
    const cells = times.map((startAt): GridCell => {
      const slot = byStart.get(startAt)
      const status: SlotStatus = slot?.status ?? 'CLOSED'
      const past = new Date(startAt).getTime() <= now
      const view: SlotView = status === 'AVAILABLE' && past ? 'PAST' : status
      return {
        startAt,
        endAt: slot?.endAt ?? ends.get(startAt) ?? startAt,
        status,
        view,
        selectable: view === 'AVAILABLE',
      }
    })
    return { courtId: court.id, courtName: court.name, cells }
  })
  return { times, rows }
}
