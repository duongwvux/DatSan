/**
 * Quy tắc chọn khung giờ cho một đơn (use-case-api.md mục 3.1, Q11):
 * - các ô 30 phút liền nhau trên đúng một sân con, tổng 60–240 phút;
 * - mọi ô phải còn trống (nằm trong giờ mở cửa, không bị chặn, chưa qua giờ);
 * - giờ bắt đầu cách hiện tại từ 3 giờ đến 30 ngày (tính cả hai biên);
 * - không kéo dài qua ngày hôm sau.
 * Chỉ để báo lỗi tại chỗ; backend vẫn kiểm tra lại.
 */

export const SLOT_MINUTES = 30
export const MIN_DURATION_MINUTES = 60
export const MAX_DURATION_MINUTES = 240
export const MIN_LEAD_MS = 3 * 60 * 60 * 1000
export const MAX_LEAD_MS = 30 * 24 * 60 * 60 * 1000

export type SelectionError =
  | 'NOT_CONTIGUOUS'
  | 'SLOT_UNAVAILABLE'
  | 'TOO_SHORT'
  | 'TOO_LONG'
  | 'TOO_SOON'
  | 'TOO_FAR'
  | 'CROSSES_MIDNIGHT'

export const SELECTION_ERROR_MESSAGE: Record<SelectionError, string> = {
  NOT_CONTIGUOUS: 'Các khung giờ phải liền nhau trên cùng một sân.',
  SLOT_UNAVAILABLE: 'Có khung giờ không còn trống trong khoảng bạn chọn.',
  TOO_SHORT: 'Đặt ít nhất 1 tiếng (2 ô).',
  TOO_LONG: 'Mỗi đơn tối đa 4 tiếng (8 ô).',
  TOO_SOON: 'Cần đặt trước giờ chơi ít nhất 3 tiếng.',
  TOO_FAR: 'Chỉ đặt trước tối đa 30 ngày.',
  CROSSES_MIDNIGHT: 'Một đơn không kéo dài sang ngày hôm sau.',
}

export interface SelectableSlot {
  startAt: string
  endAt: string
  /** true khi ô còn trống và chưa qua giờ. */
  selectable: boolean
}

export interface SlotRange {
  courtId: string
  /** Chỉ số ô đầu và cuối (tính cả hai) trong mảng ô của sân. */
  start: number
  end: number
}

export function validateSelection(
  slots: SelectableSlot[],
  range: Pick<SlotRange, 'start' | 'end'>,
  now: number = Date.now(),
): SelectionError | null {
  if (range.end < range.start) return 'TOO_SHORT'
  const picked = slots.slice(range.start, range.end + 1)
  if (picked.length === 0) return 'TOO_SHORT'

  for (let i = 1; i < picked.length; i += 1) {
    if (picked[i]!.startAt !== picked[i - 1]!.endAt) return 'NOT_CONTIGUOUS'
  }
  if (picked.some((slot) => !slot.selectable)) return 'SLOT_UNAVAILABLE'

  const startMs = new Date(picked[0]!.startAt).getTime()
  const endMs = new Date(picked[picked.length - 1]!.endAt).getTime()
  const minutes = (endMs - startMs) / 60_000

  if (minutes < MIN_DURATION_MINUTES) return 'TOO_SHORT'
  if (minutes > MAX_DURATION_MINUTES) return 'TOO_LONG'
  if (startMs - now < MIN_LEAD_MS) return 'TOO_SOON'
  if (startMs - now > MAX_LEAD_MS) return 'TOO_FAR'
  if (businessDayKey(startMs) !== businessDayKey(endMs - 1)) return 'CROSSES_MIDNIGHT'
  return null
}

/**
 * Bấm vào một ô: cùng sân và nối được với vùng đang chọn thì mở rộng; bấm ô đầu/cuối thì thu gọn;
 * ngược lại bắt đầu vùng mới (tự lấy thêm ô kế tiếp nếu còn trống để đủ 1 tiếng).
 */
export function nextSelection(
  current: SlotRange | null,
  courtId: string,
  index: number,
  slots: SelectableSlot[],
): SlotRange | null {
  if (current && current.courtId === courtId) {
    if (index >= current.start && index <= current.end) {
      if (current.start === current.end) return null
      if (index === current.end) return { ...current, end: current.end - 1 }
      if (index === current.start) return { ...current, start: current.start + 1 }
      return { ...current, end: index }
    }
    const from = Math.min(index, current.start)
    const to = Math.max(index, current.end)
    if (slots.slice(from, to + 1).every((slot) => slot.selectable)) return { courtId, start: from, end: to }
  }
  const next = slots[index + 1]
  const end = next && next.selectable && next.startAt === slots[index]!.endAt ? index + 1 : index
  return { courtId, start: index, end }
}

/** Ngày nghiệp vụ (giờ Việt Nam, UTC+7, không có giờ mùa hè). */
function businessDayKey(ms: number) {
  return Math.floor((ms + 7 * 60 * 60 * 1000) / 86_400_000)
}
