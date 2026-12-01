import type { CourtAvailability } from '@/entities/court'
import { buildGrid } from '../build-grid'

const slot = (start: string, status: CourtAvailability['slots'][number]['status']) => {
  const startAt = new Date(start).toISOString()
  return { startAt, endAt: new Date(new Date(start).getTime() + 30 * 60_000).toISOString(), status }
}

describe('buildGrid', () => {
  it('ghép các sân về cùng cột thời gian, ô thiếu là ngoài giờ mở cửa, ô đã qua là PAST', () => {
    const a: CourtAvailability = {
      courtId: 'a',
      date: '2026-12-10',
      slotMinutes: 30,
      slots: [slot('2026-12-10T06:00:00+07:00', 'AVAILABLE'), slot('2026-12-10T06:30:00+07:00', 'BOOKED')],
    }
    const b: CourtAvailability = {
      courtId: 'b',
      date: '2026-12-10',
      slotMinutes: 30,
      slots: [slot('2026-12-10T06:30:00+07:00', 'AVAILABLE'), slot('2026-12-10T07:00:00+07:00', 'HELD')],
    }
    const now = new Date('2026-12-10T06:10:00+07:00').getTime()
    const grid = buildGrid(
      [
        { id: 'a', name: 'Sân 1' },
        { id: 'b', name: 'Sân 2' },
      ],
      [a, b],
      now,
    )
    expect(grid.times).toHaveLength(3)
    expect(grid.rows[0]!.cells.map((cell) => cell.view)).toEqual(['PAST', 'BOOKED', 'CLOSED'])
    expect(grid.rows[1]!.cells.map((cell) => cell.view)).toEqual(['CLOSED', 'AVAILABLE', 'HELD'])
    expect(grid.rows[1]!.cells[1]!.selectable).toBe(true)
    expect(grid.rows[0]!.cells[0]!.selectable).toBe(false)
  })
})
