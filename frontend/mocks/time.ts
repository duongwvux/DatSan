/** Tiện ích thời gian cho mock (giờ Việt Nam cố định UTC+7). */

export const MINUTE = 60_000
export const HOUR = 60 * MINUTE
export const DAY = 24 * HOUR
const VN_OFFSET = 7 * HOUR

export const now = () => Date.now()
export const iso = (ms: number) => new Date(ms).toISOString()

/** Ngày `YYYY-MM-DD` theo giờ Việt Nam của một thời điểm. */
export function vnDate(ms: number = Date.now()) {
  return new Date(ms + VN_OFFSET).toISOString().slice(0, 10)
}

/** Ngày cách hôm nay `offset` ngày. */
export function vnDateOffset(offset: number) {
  return vnDate(Date.now() + offset * DAY)
}

/** `YYYY-MM-DD` + `HH:mm` (giờ VN) → ms UTC. */
export function vnAt(date: string, hhmm: string) {
  return new Date(`${date}T${hhmm}:00+07:00`).getTime()
}

/** Phút trong ngày (giờ VN) của một thời điểm. */
export function vnMinutes(ms: number) {
  const d = new Date(ms + VN_OFFSET)
  return d.getUTCHours() * 60 + d.getUTCMinutes()
}

/** 1 = Thứ Hai … 7 = Chủ nhật. */
export function dayOfWeek(date: string) {
  const day = new Date(`${date}T00:00:00Z`).getUTCDay()
  return day === 0 ? 7 : day
}

export function toMinutes(hhmm: string) {
  const [h, m] = hhmm.split(':').map(Number)
  return (h ?? 0) * 60 + (m ?? 0)
}

export function toClock(minutes: number) {
  return `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`
}

export function overlaps(aStart: number, aEnd: number, bStart: number, bEnd: number) {
  return aStart < bEnd && bStart < aEnd
}
