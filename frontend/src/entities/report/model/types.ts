import type { IsoDateTime, Uuid } from '@/shared/api'

export type ReportStatus = 'OPEN' | 'RESOLVED'

export interface Report {
  id: Uuid
  title: string
  content: string
  relatedBookingCode: string | null
  attachments: Array<{ fileName: string; url: string | null }>
  status: ReportStatus
  createdAt: IsoDateTime
  resolution: { note: string; resolvedAt: IsoDateTime } | null
  reporter?: { fullName: string; accountCode: string }
}

/** CreateReportRequest — nội dung tối đa 5000 ký tự. */
export interface CreateReportRequest {
  title: string
  content: string
  relatedBookingId?: Uuid | null
  attachmentUploadIds: Uuid[]
}
