import type { Booking, BookingGroup, BookingStatus, BookingType } from '../model/types'

/** Nhãn tiếng Việt và màu (design tokens) cho 9 trạng thái. */
export const BOOKING_STATUS_VIEW: Record<BookingStatus, { label: string; className: string }> = {
  HOLD: { label: 'Đang giữ chỗ', className: 'border-warning/40 bg-warning/20 text-foreground' },
  PAYMENT_GRACE: { label: 'Đang chờ đối soát', className: 'border-warning/40 bg-warning/10 text-foreground' },
  PAID: { label: 'Chờ chủ sân xác nhận', className: 'border-court-blue/30 bg-court-blue/10 text-court-blue' },
  CONFIRMED: { label: 'Đã xác nhận', className: 'border-success/30 bg-success/15 text-success' },
  COMPLETED: { label: 'Đã chơi', className: 'border-transparent bg-court-green text-white' },
  NO_SHOW: { label: 'Vắng mặt', className: 'border-destructive/30 bg-destructive/10 text-destructive' },
  CANCELLED: { label: 'Đã hủy', className: 'border-destructive/30 bg-destructive/10 text-destructive' },
  REFUNDED: { label: 'Đã hoàn tiền', className: 'border-border bg-muted text-muted-foreground' },
  EXPIRED: { label: 'Hết hạn giữ chỗ', className: 'border-border bg-muted text-muted-foreground' },
}

export function bookingStatusLabel(status: BookingStatus) {
  return BOOKING_STATUS_VIEW[status].label
}

export const BOOKING_TYPE_LABEL: Record<BookingType, string> = {
  MEMBER_BOOKING: 'Thành viên đặt',
  OWNER_GUEST_BOOKING: 'Đặt hộ khách',
}

export const BOOKING_GROUP_LABEL: Record<BookingGroup, string> = {
  upcoming: 'Sắp tới',
  played: 'Đã chơi',
  cancelled: 'Đã hủy',
}

const HOUR = 60 * 60 * 1000

/** Mốc hủy của thành viên với đơn đã trả tiền: now ≤ startAt − 12h. */
export const MEMBER_CANCEL_LEAD_MS = 12 * HOUR

export type MemberCancelCheck =
  { allowed: true; refund: boolean } | { allowed: false; reason: 'WINDOW_CLOSED' | 'INVALID_STATE' }

/**
 * Thành viên được hủy không (use-case-api.md mục 3.2, T07/T10/T13/T15):
 * - HOLD/PAYMENT_GRACE: hủy ngay, không phát sinh hoàn tiền;
 * - PAID/CONFIRMED: chỉ khi còn ≥ 12 giờ trước giờ chơi, hoàn 100%.
 */
export function checkMemberCancel(
  booking: Pick<Booking, 'status' | 'startAt'>,
  now: number = Date.now(),
): MemberCancelCheck {
  if (booking.status === 'HOLD' || booking.status === 'PAYMENT_GRACE') return { allowed: true, refund: false }
  if (booking.status === 'PAID' || booking.status === 'CONFIRMED') {
    return new Date(booking.startAt).getTime() - now >= MEMBER_CANCEL_LEAD_MS
      ? { allowed: true, refund: true }
      : { allowed: false, reason: 'WINDOW_CLOSED' }
  }
  return { allowed: false, reason: 'INVALID_STATE' }
}

/** Chủ sân chốt kết quả trong [endAt, endAt + 24h]. */
export function isResultWindowOpen(booking: Pick<Booking, 'status' | 'endAt'>, now: number = Date.now()) {
  if (booking.status !== 'CONFIRMED') return false
  const end = new Date(booking.endAt).getTime()
  return now >= end && now <= end + 24 * HOUR
}

/** Đơn HOLD còn hạn giữ chỗ → có thể tiếp tục thanh toán. */
export function canContinuePayment(
  booking: Pick<Booking, 'status' | 'holdExpiresAt' | 'graceExpiresAt'>,
  now: number = Date.now(),
) {
  if (booking.status === 'HOLD')
    return !!booking.holdExpiresAt && new Date(booking.holdExpiresAt).getTime() > now
  if (booking.status === 'PAYMENT_GRACE')
    return !!booking.graceExpiresAt && new Date(booking.graceExpiresAt).getTime() > now
  return false
}

/** Q12: còn được sửa đánh giá. */
export function canEditReview(review: { editableUntil: string } | null, now: number = Date.now()) {
  return !!review && new Date(review.editableUntil).getTime() > now
}

export function durationMinutes(booking: Pick<Booking, 'startAt' | 'endAt'>) {
  return Math.round((new Date(booking.endAt).getTime() - new Date(booking.startAt).getTime()) / 60_000)
}

export function formatDuration(minutes: number) {
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  return [hours ? `${hours} giờ` : '', rest ? `${rest} phút` : ''].filter(Boolean).join(' ')
}
