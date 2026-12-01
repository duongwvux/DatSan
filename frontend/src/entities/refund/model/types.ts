import type { IsoDateTime, Money, Uuid } from '@/shared/api'

export type RefundReason = 'MEMBER_CANCELLED' | 'OWNER_REJECTED' | 'OWNER_CANCELLED' | 'APPROVAL_TIMEOUT'

/** Đơn thành viên: PENDING → OWNER_CONFIRMED → COMPLETED (cần cả hai xác nhận). */
export type RefundStatus = 'PENDING' | 'OWNER_CONFIRMED' | 'COMPLETED'

/** RefundResponse — use-case-api.md mục 7.2, thêm dữ liệu chủ sân khai báo khi xác nhận đã hoàn. */
export interface Refund {
  id: Uuid
  bookingId: Uuid
  reason: RefundReason
  amountDue: Money
  status: RefundStatus
  dueAt: IsoDateTime
  ownerConfirmedAt: IsoDateTime | null
  memberConfirmedAt: IsoDateTime | null
  escalatedAt: IsoDateTime | null
  refundedAmount: Money | null
  refundedAt: IsoDateTime | null
  transferReference: string | null
}

/** Phần tử danh sách hoàn tiền ở khu vực chủ sân / quản trị: kèm thông tin đơn và các bên. */
export interface RefundListItem extends Refund {
  bookingCode: string
  venueName: string
  courtName: string
  startAt: IsoDateTime
  member: { fullName: string; accountCode: string; phone: string | null }
  owner: { fullName: string; phone: string | null }
  /** Hạn quản trị viên xử lý: escalatedAt + 48h. */
  resolutionDueAt: IsoDateTime | null
  resolution: { note: string; contactedParties: string[]; resolvedAt: IsoDateTime } | null
}

export interface CompleteRefundRequest {
  refundedAmount: Money
  refundedAt: IsoDateTime
  transferReference: string
  proofFileId?: Uuid | null
  note?: string
}

export interface RefundResolutionRequest {
  note: string
  contactedParties: Array<'OWNER' | 'MEMBER'>
}
