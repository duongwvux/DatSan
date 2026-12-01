import dayjs from 'dayjs'
import 'dayjs/locale/vi'
import relativeTime from 'dayjs/plugin/relativeTime'
import timezone from 'dayjs/plugin/timezone'
import utc from 'dayjs/plugin/utc'

dayjs.extend(utc)
dayjs.extend(timezone)
dayjs.extend(relativeTime)
dayjs.locale('vi')

/** Múi giờ nghiệp vụ — use-case-api.md mục 3.1. */
export const BUSINESS_TZ = 'Asia/Ho_Chi_Minh'

const vndFormatter = new Intl.NumberFormat('vi-VN', {
  style: 'currency',
  currency: 'VND',
  maximumFractionDigits: 0,
})

export function formatVnd(amount: number) {
  return vndFormatter.format(amount)
}

/** Rút gọn: 120000 → "120k". Dùng cho nhãn giá nhỏ. */
export function formatVndShort(amount: number) {
  if (amount >= 1_000_000) return `${(amount / 1_000_000).toFixed(1).replace(/\.0$/, '')}tr`
  if (amount >= 1_000) return `${Math.round(amount / 1_000)}k`
  return `${amount}đ`
}

export function toBusinessTime(iso: string) {
  return dayjs(iso).tz(BUSINESS_TZ)
}

export function formatDateTime(iso: string) {
  return toBusinessTime(iso).format('HH:mm, DD/MM/YYYY')
}

export function formatTimeRange(startIso: string, endIso: string) {
  const start = toBusinessTime(startIso)
  const end = toBusinessTime(endIso)
  return `${start.format('HH:mm')}–${end.format('HH:mm')} · ${start.format('dd, DD/MM')}`
}

/** Ngày (UTC ISO hoặc `YYYY-MM-DD`) → "28/11/2026". */
export function formatDate(value: string) {
  return /^\d{4}-\d{2}-\d{2}$/.test(value)
    ? dayjs(value).format('DD/MM/YYYY')
    : toBusinessTime(value).format('DD/MM/YYYY')
}

/** "18:00" theo giờ Việt Nam. */
export function formatTime(iso: string) {
  return toBusinessTime(iso).format('HH:mm')
}

/** Ngày nghiệp vụ `YYYY-MM-DD` của một thời điểm UTC. */
export function businessDate(iso: string) {
  return toBusinessTime(iso).format('YYYY-MM-DD')
}

/** Ghép ngày `YYYY-MM-DD` + phút trong ngày (giờ Việt Nam) → ISO có offset +07:00 như ví dụ mục 7.1. */
export function businessDateTime(date: string, minutesOfDay: number) {
  const h = String(Math.floor(minutesOfDay / 60)).padStart(2, '0')
  const m = String(minutesOfDay % 60).padStart(2, '0')
  return `${date}T${h}:${m}:00+07:00`
}

/** "HH:mm" → số phút trong ngày. */
export function minutesOf(hhmm: string) {
  const [h, m] = hhmm.split(':').map(Number)
  return (h ?? 0) * 60 + (m ?? 0)
}

/** Số phút trong ngày → "HH:mm". */
export function clockOf(minutes: number) {
  return `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`
}

export function formatRelative(iso: string) {
  return dayjs(iso).fromNow()
}

export { dayjs }
