import type { IsoDateTime, Money, Uuid } from '@/shared/api'

/** Danh sách đen của địa điểm (UC-15). Gỡ là gỡ mềm: giữ bản ghi, ghi `removedAt`. */
export interface BlacklistEntry {
  id: Uuid
  member: { fullName: string; accountCode: string }
  relatedBookingCode: string | null
  debtAmount: Money
  reason: string
  createdAt: IsoDateTime
  removedAt: IsoDateTime | null
}

export interface CreateBlacklistEntryRequest {
  memberAccountCode: string
  relatedBookingId?: Uuid | null
  relatedBookingCode?: string | null
  debtAmount: Money
  reason: string
}
