import type { IsoDate, IsoDateTime, Money, Uuid } from '@/shared/api'
import type { Refund } from '@/entities/refund/@x/booking'

/** use-case-api.md mục 3.2 — 9 trạng thái được lưu. */
export type BookingStatus =
  | 'HOLD'
  | 'PAYMENT_GRACE'
  | 'PAID'
  | 'CONFIRMED'
  | 'EXPIRED'
  | 'CANCELLED'
  | 'REFUNDED'
  | 'NO_SHOW'
  | 'COMPLETED'

export const BOOKING_STATUSES: BookingStatus[] = [
  'HOLD',
  'PAYMENT_GRACE',
  'PAID',
  'CONFIRMED',
  'COMPLETED',
  'NO_SHOW',
  'CANCELLED',
  'REFUNDED',
  'EXPIRED',
]

export type BookingType = 'MEMBER_BOOKING' | 'OWNER_GUEST_BOOKING'

export type BookingGroup = 'upcoming' | 'played' | 'cancelled'

export interface InvoiceLine {
  startAt: IsoDateTime
  endAt: IsoDateTime
  /** Nhãn mức giá áp dụng, ví dụ "Giờ thường", "Giờ cao điểm", "Ngày lễ". */
  label: string
  pricePerHour: Money
  amount: Money
}

export interface Invoice {
  subtotalAmount: Money
  discountAmount: Money
  totalAmount: Money
  currency: 'VND'
  discountCode: string | null
  /** Tạm tính theo từng đoạn giá (báo giá và chi tiết đơn). */
  lines?: InvoiceLine[]
}

/** Thông tin sân/địa điểm tối thiểu để hiển thị đơn. */
export interface BookingPlace {
  venueId: Uuid
  venueName: string
  venueAddress: string
  courtName: string
  sportName: string
}

export interface BookingStatusEvent {
  status: BookingStatus
  occurredAt: IsoDateTime
  note: string | null
}

export interface BookingReview {
  id: Uuid
  rating: number
  content: string
  createdAt: IsoDateTime
  /** Q12: được sửa trong 7 × 24 giờ kể từ lúc tạo. */
  editableUntil: IsoDateTime
}

/** BookingResponse — mục 7.1, bổ sung thông tin hiển thị. */
export interface Booking {
  id: Uuid
  bookingCode: string
  bookingType: BookingType
  courtId: Uuid
  place: BookingPlace
  status: BookingStatus
  startAt: IsoDateTime
  endAt: IsoDateTime
  invoice: Invoice
  note: string | null
  createdAt: IsoDateTime
  holdExpiresAt: IsoDateTime | null
  graceExpiresAt: IsoDateTime | null
  paidAt: IsoDateTime | null
  approvalDeadline: IsoDateTime | null
  confirmedAt: IsoDateTime | null
  cancelledAt: IsoDateTime | null
  cancelReason: string | null
  resultOverdue: boolean
  refund: Refund | null
  review: BookingReview | null
  statusHistory?: BookingStatusEvent[]
}

export interface BookingQuoteRequest {
  courtId: Uuid
  startAt: IsoDateTime
  endAt: IsoDateTime
  discountCode: string | null
  note?: string
}

export type CreateBookingRequest = BookingQuoteRequest

export interface BookingQuote {
  courtId: Uuid
  startAt: IsoDateTime
  endAt: IsoDateTime
  invoice: Invoice
  /** Mục 4.2: cảnh báo đã có 2 đơn CONFIRMED trong ngày, không chặn. */
  quotaWarning: boolean
}

/* ---------- Khu vực chủ sân ---------- */

export interface GuestInfo {
  fullName: string
  dateOfBirth: IsoDate
  phone: string
}

/** OwnerBookingResponse — mục 7.2. */
export interface OwnerBooking extends Booking {
  member: { fullName: string; accountCode: string | null; phone: string | null } | null
  guest: GuestInfo | null
  actualReceived: Money
  /** endAt + 24h. */
  resultDeadline: IsoDateTime
}

export interface OwnerBookingParams {
  status?: BookingStatus
  type?: BookingType
  from?: IsoDate
  to?: IsoDate
  page?: number
  size?: number
}

export interface CreateGuestBookingRequest {
  courtId: Uuid
  startAt: IsoDateTime
  endAt: IsoDateTime
  discountCode: string | null
  guest: GuestInfo
  actualReceived: Money
  note?: string
}

export interface OwnerCancelBookingRequest {
  reason: string
  /** Q14: bắt buộc khi hủy đơn Guest đã thu tiền. */
  refund?: { refundedAmount: Money; refundedAt: IsoDateTime; proofFileId?: Uuid | null }
}

export interface BookingResultRequest {
  attendance: 'ATTENDED' | 'ABSENT'
  actualReceived?: Money
}
