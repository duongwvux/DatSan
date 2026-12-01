import type { IsoDate, IsoDateTime, Money, Uuid } from '@/shared/api'

/** Giờ mở cửa theo thứ: 1 = Thứ Hai … 7 = Chủ nhật; giờ dạng `HH:mm`. */
export interface CourtOpeningHour {
  dayOfWeek: number
  openTime: string
  closeTime: string
  closed: boolean
}

/** Sân con (chủ sân quản lý). `hidden: true` là ẩn khỏi đặt sân. */
export interface Court {
  id: Uuid
  venueId: Uuid
  name: string
  sportId: Uuid
  sportName: string
  hidden: boolean
  openingHours: CourtOpeningHour[]
}

export interface CreateCourtRequest {
  name: string
  sportId: Uuid
}

export interface UpdateCourtRequest {
  name?: string
  sportId?: Uuid
  hidden?: boolean
}

/**
 * Trạng thái một ô 30 phút trong lịch trống (GET /courts/{id}/availability?date=).
 * Ô "đã qua" được frontend tự tính theo giờ hiện tại.
 */
export type SlotStatus = 'AVAILABLE' | 'HELD' | 'BOOKED' | 'BLOCKED' | 'CLOSED'

export interface AvailabilitySlot {
  startAt: IsoDateTime
  endAt: IsoDateTime
  status: SlotStatus
}

/** Lịch trống là tài nguyên tổng hợp theo ngày, không phân trang (mục 5.1). */
export interface CourtAvailability {
  courtId: Uuid
  date: IsoDate
  slotMinutes: 30
  slots: AvailabilitySlot[]
}

/** Sự kiện realtime trên `/topic/courts/{courtId}/availability/{date}` (mục 5.2). */
export interface AvailabilityEvent {
  eventId: string
  courtId: Uuid
  startAt: IsoDateTime
  endAt: IsoDateTime
  available: boolean
}

/** Q10: ngày lễ > theo thứ > mặc định. */
export type PriceRuleKind = 'DEFAULT' | 'WEEKDAY' | 'HOLIDAY'

export interface PriceRule {
  id: Uuid
  courtId: Uuid
  kind: PriceRuleKind
  /** Chỉ với WEEKDAY. */
  daysOfWeek: number[] | null
  /** Chỉ với HOLIDAY. */
  date: IsoDate | null
  startTime: string
  endTime: string
  pricePerHour: Money
}

export type PriceRuleRequest = Omit<PriceRule, 'id' | 'courtId'>

/** Khoảng chặn lịch (bảo trì, sự cố). */
export interface CourtBlock {
  id: Uuid
  courtId: Uuid
  startAt: IsoDateTime
  endAt: IsoDateTime
  reason: string
}

export interface CreateBlockRequest {
  startAt: IsoDateTime
  endAt: IsoDateTime
  reason: string
}
