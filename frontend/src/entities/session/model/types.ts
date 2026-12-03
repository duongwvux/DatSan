import type { IsoDate, Uuid } from '@/shared/api'

/** Q02: một tài khoản có tập vai trò; OWNER vẫn giữ MEMBER. */
export type Role = 'MEMBER' | 'OWNER' | 'ADMIN'

export type Gender = 'MALE' | 'FEMALE' | 'OTHER'

export const GENDER_LABEL: Record<Gender, string> = {
  MALE: 'Nam',
  FEMALE: 'Nữ',
  OTHER: 'Khác',
}

/** Q20: GET /users/me. Ba trường hồ sơ cuối là tùy chọn — dùng để điền sẵn form sửa hồ sơ nếu backend trả. */
export interface CurrentUser {
  id: Uuid
  accountCode: string
  fullName: string
  email: string
  emailVerified: boolean
  phone: string | null
  avatarUrl: string | null
  roles: Role[]
  gender?: Gender | null
  dateOfBirth?: IsoDate | null
  contactAddress?: string | null
}

/** RegisterRequest — use-case-api.md mục 7.2 (Q03). */
export interface RegisterRequest {
  fullName: string
  gender: Gender
  dateOfBirth: IsoDate
  contactAddress: string
  email: string
  phone: string
  password: string
}

/** UpdateProfileRequest — không có email, vai trò (mục 6.1). */
export interface UpdateProfileRequest {
  fullName?: string
  gender?: Gender
  dateOfBirth?: IsoDate
  contactAddress?: string
  phone?: string
  avatarUploadId?: Uuid | null
}

export interface ChangePasswordRequest {
  currentPassword: string
  newPassword: string
}

/** GET /users/me/sign-in-methods: tài khoản chỉ có Google thì `hasPassword = false`. */
export interface SignInMethods {
  hasPassword: boolean
  providers: string[]
}
