import type { IsoDateTime, Uuid } from '@/shared/api'

export type AccountStatus = 'ACTIVE' | 'LOCKED'

/** Người dùng trong trang quản trị (UC-18). */
export interface AdminUser {
  id: Uuid
  accountCode: string
  fullName: string
  email: string
  phone: string | null
  roles: Array<'MEMBER' | 'OWNER' | 'ADMIN'>
  status: AccountStatus
  lockReason: string | null
  lockedAt: IsoDateTime | null
  createdAt: IsoDateTime
}

export interface AdminUserParams {
  q?: string
  page?: number
  size?: number
}
