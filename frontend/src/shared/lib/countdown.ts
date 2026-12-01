import { useEffect, useState } from 'react'

/** Số giây còn lại tới `deadline` (ISO), không âm. Làm tròn lên để 0 chỉ xuất hiện khi đã quá mốc. */
export function secondsUntil(deadline: string | null | undefined, now: number = Date.now()) {
  if (!deadline) return 0
  return Math.max(0, Math.ceil((new Date(deadline).getTime() - now) / 1000))
}

/** 277 → "04:37"; 3725 → "1:02:05". */
export function formatCountdown(totalSeconds: number) {
  const seconds = Math.max(0, Math.floor(totalSeconds))
  const h = Math.floor(seconds / 3600)
  const m = Math.floor((seconds % 3600) / 60)
  const s = seconds % 60
  const pad = (value: number) => String(value).padStart(2, '0')
  return h > 0 ? `${h}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`
}

/** "còn 3 giờ 20 phút" — dùng cho hạn dài (hạn duyệt, hạn hoàn tiền). */
export function formatDurationLong(totalSeconds: number) {
  const minutes = Math.max(0, Math.floor(totalSeconds / 60))
  const days = Math.floor(minutes / 1440)
  const hours = Math.floor((minutes % 1440) / 60)
  const rest = minutes % 60
  if (days > 0) return `${days} ngày ${hours} giờ`
  if (hours > 0) return `${hours} giờ ${rest} phút`
  return `${rest} phút`
}

/** Đếm ngược theo giây, cập nhật mỗi giây. Trả 0 khi không có hạn hoặc đã quá hạn. */
export function useCountdown(deadline: string | null | undefined) {
  const [now, setNow] = useState(() => Date.now())

  useEffect(() => {
    if (!deadline) return
    const timer = window.setInterval(() => setNow(Date.now()), 1000)
    return () => window.clearInterval(timer)
  }, [deadline])

  return secondsUntil(deadline, now)
}
