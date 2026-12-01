import type { IsoDate, IsoDateTime, PageParams, Uuid } from '@/shared/api'

export type OwnerApplicationStatus = 'PENDING' | 'APPROVED' | 'REJECTED'

/** Bốn loại giấy tờ theo mo-ta-du-an.md. */
export type OwnerDocumentType =
  'BUSINESS_REGISTRATION' | 'LAND_USE_OR_LEASE' | 'FIRE_SAFETY' | 'FACILITY_EQUIPMENT'

export const OWNER_DOCUMENT_LABEL: Record<OwnerDocumentType, string> = {
  BUSINESS_REGISTRATION: 'Giấy đề nghị đăng ký hộ kinh doanh',
  LAND_USE_OR_LEASE: 'Giấy chứng nhận quyền sử dụng đất hoặc hợp đồng thuê mặt bằng',
  FIRE_SAFETY: 'Hồ sơ phòng cháy, chữa cháy',
  FACILITY_EQUIPMENT: 'Hồ sơ cơ sở vật chất, trang thiết bị thể thao',
}

export const OWNER_APPLICATION_STATUS_LABEL: Record<OwnerApplicationStatus, string> = {
  PENDING: 'Đang chờ duyệt',
  APPROVED: 'Đã được duyệt',
  REJECTED: 'Bị từ chối',
}

/** OwnerApplicationRequest — use-case-api.md mục 7.2. */
export interface OwnerApplicationRequest {
  // Cá nhân
  dateOfBirth: IsoDate
  nationalId: string
  nationalIdIssueDate: IsoDate
  permanentAddress: string
  phone: string
  // Hộ kinh doanh
  businessName: string
  registeredAddress: string
  businessSector: string
  businessCapital: number
  employeeCount: number
  establishmentSubject: string
  // Địa điểm dự kiến
  proposedVenueName: string
  proposedVenueAddress: string
  sportIds: Uuid[]
  proposedAreaM2: number
  proposedCourtCount: number
  openingHours: string
  facilityDescription: string
  // Nhận tiền
  bankName: string
  bankAccountNumber: string
  bankAccountHolder: string
  // Giấy tờ
  documents: Array<{ type: OwnerDocumentType; uploadId: Uuid }>
}

/** Hồ sơ của chính mình — không trả lại CCCD, số tài khoản đầy đủ (mục 7). */
export interface OwnerApplication {
  id: Uuid
  status: OwnerApplicationStatus
  proposedVenueName: string
  proposedVenueAddress: string
  businessName: string
  submittedAt: IsoDateTime
  decidedAt: IsoDateTime | null
  rejectionReason: string | null
}

/** Chi tiết cho quản trị viên khi duyệt (được xem giấy tờ riêng tư). */
export interface AdminOwnerApplication extends OwnerApplication {
  applicant: { id: Uuid; fullName: string; email: string; accountCode: string }
  detail: Omit<OwnerApplicationRequest, 'documents' | 'sportIds'> & { sportNames: string[] }
  documents: Array<{ type: OwnerDocumentType; fileName: string; url: string }>
}

export interface AdminOwnerApplicationParams extends PageParams {
  status?: OwnerApplicationStatus
}

export interface OwnerApplicationDecisionRequest {
  decision: 'APPROVED' | 'REJECTED'
  reason?: string
}
