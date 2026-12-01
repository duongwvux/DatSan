import type { IsoDate, IsoDateTime, Uuid } from '@/shared/api'

export type ContentStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

export const CONTENT_STATUS_LABEL: Record<ContentStatus, string> = {
  PENDING: 'Chờ duyệt',
  APPROVED: 'Đã duyệt',
  REJECTED: 'Bị từ chối',
}

/** Mã giảm giá (UC-14). Chỉ mã đã duyệt mới áp dụng được. */
export interface DiscountCode {
  id: Uuid
  code: string
  courtIds: Uuid[]
  courtNames: string[]
  validFrom: IsoDate
  validTo: IsoDate
  percentOff: number
  status: ContentStatus
  rejectionReason: string | null
  venueName: string
  createdAt: IsoDateTime
}

export interface CreateDiscountCodeRequest {
  code: string
  courtIds: Uuid[]
  validFrom: IsoDate
  validTo: IsoDate
  percentOff: number
}

/** Thông báo / khuyến mãi; hiển thị tối đa 3 tháng sau khi duyệt. */
export interface Announcement {
  id: Uuid
  venueId: Uuid
  venueName: string
  title: string
  content: string
  imageUrls: string[]
  status: ContentStatus
  rejectionReason: string | null
  createdAt: IsoDateTime
  approvedAt: IsoDateTime | null
  visibleUntil: IsoDateTime | null
}

export interface CreateAnnouncementRequest {
  title: string
  content: string
  imageUploadIds: Uuid[]
}

export interface ContentDecisionRequest {
  decision: 'APPROVED' | 'REJECTED'
  reason?: string
}
