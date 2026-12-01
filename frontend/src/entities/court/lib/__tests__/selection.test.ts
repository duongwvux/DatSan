import { nextSelection, validateSelection, type SelectableSlot } from '../selection'

const HOUR = 3_600_000
/** Ô 30 phút liên tiếp bắt đầu từ `start` (giờ Việt Nam). */
function slots(start: string, count: number, unavailable: number[] = []): SelectableSlot[] {
  const base = new Date(start).getTime()
  return Array.from({ length: count }, (_, index) => ({
    startAt: new Date(base + index * 30 * 60_000).toISOString(),
    endAt: new Date(base + (index + 1) * 30 * 60_000).toISOString(),
    selectable: !unavailable.includes(index),
  }))
}

describe('validateSelection (Q11, mục 3.1)', () => {
  const day = slots('2026-12-10T06:00:00+07:00', 32) // 06:00 → 22:00
  const now = new Date('2026-12-09T12:00:00+07:00').getTime()

  it('chấp nhận 60 phút và 240 phút', () => {
    expect(validateSelection(day, { start: 0, end: 1 }, now)).toBeNull()
    expect(validateSelection(day, { start: 0, end: 7 }, now)).toBeNull()
  })

  it('từ chối dưới 60 phút và trên 240 phút', () => {
    expect(validateSelection(day, { start: 0, end: 0 }, now)).toBe('TOO_SHORT')
    expect(validateSelection(day, { start: 0, end: 8 }, now)).toBe('TOO_LONG')
  })

  it('từ chối khi có ô không còn trống', () => {
    const busy = slots('2026-12-10T06:00:00+07:00', 8, [2])
    expect(validateSelection(busy, { start: 0, end: 3 }, now)).toBe('SLOT_UNAVAILABLE')
  })

  it('đặt trước đúng 3 giờ được chấp nhận, ít hơn bị từ chối', () => {
    const start = new Date(day[0]!.startAt).getTime()
    expect(validateSelection(day, { start: 0, end: 1 }, start - 3 * HOUR)).toBeNull()
    expect(validateSelection(day, { start: 0, end: 1 }, start - 3 * HOUR + 60_000)).toBe('TOO_SOON')
  })

  it('đặt trước đúng 30 ngày được chấp nhận, quá 30 ngày bị từ chối', () => {
    const start = new Date(day[0]!.startAt).getTime()
    expect(validateSelection(day, { start: 0, end: 1 }, start - 30 * 24 * HOUR)).toBeNull()
    expect(validateSelection(day, { start: 0, end: 1 }, start - 30 * 24 * HOUR - 60_000)).toBe('TOO_FAR')
  })

  it('không cho kéo dài qua ngày hôm sau', () => {
    const late = slots('2026-12-10T23:00:00+07:00', 4)
    expect(validateSelection(late, { start: 0, end: 3 }, now)).toBe('CROSSES_MIDNIGHT')
  })

  it('không cho các ô không liền mạch về thời gian', () => {
    const gap = [...slots('2026-12-10T06:00:00+07:00', 2), ...slots('2026-12-10T08:00:00+07:00', 2)]
    expect(validateSelection(gap, { start: 1, end: 2 }, now)).toBe('NOT_CONTIGUOUS')
  })
})

describe('nextSelection', () => {
  const row = slots('2026-12-10T06:00:00+07:00', 10, [5])

  it('bấm ô đầu tiên tự lấy thêm ô kế tiếp để đủ 1 tiếng', () => {
    expect(nextSelection(null, 'c1', 0, row)).toEqual({ courtId: 'c1', start: 0, end: 1 })
  })

  it('mở rộng vùng chọn khi bấm ô xa hơn trên cùng sân', () => {
    expect(nextSelection({ courtId: 'c1', start: 0, end: 1 }, 'c1', 3, row)).toEqual({
      courtId: 'c1',
      start: 0,
      end: 3,
    })
  })

  it('không mở rộng qua ô đã đặt — bắt đầu vùng mới', () => {
    expect(nextSelection({ courtId: 'c1', start: 0, end: 1 }, 'c1', 6, row)).toEqual({
      courtId: 'c1',
      start: 6,
      end: 7,
    })
  })

  it('bấm lại ô cuối thì thu gọn, bấm ô duy nhất thì bỏ chọn', () => {
    expect(nextSelection({ courtId: 'c1', start: 0, end: 2 }, 'c1', 2, row)).toEqual({
      courtId: 'c1',
      start: 0,
      end: 1,
    })
    expect(nextSelection({ courtId: 'c1', start: 3, end: 3 }, 'c1', 3, row)).toBeNull()
  })

  it('chọn sân khác thì bắt đầu vùng mới', () => {
    expect(nextSelection({ courtId: 'c1', start: 0, end: 1 }, 'c2', 4, row)).toEqual({
      courtId: 'c2',
      start: 4,
      end: 4,
    })
  })
})
