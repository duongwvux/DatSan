import { http, refreshAccessToken, type TokenResponse } from '@/shared/api'
import type {
  ChangePasswordRequest,
  CurrentUser,
  RegisterRequest,
  UpdateProfileRequest,
} from '../model/types'

export const sessionApi = {
  login: (body: { email: string; password: string }) =>
    http.post<TokenResponse>('/auth/login', body).then((res) => res.data),

  logout: () => http.post<void>('/auth/logout'),

  getMe: () => http.get<CurrentUser>('/users/me').then((res) => res.data),

  /** Khôi phục phiên khi tải trang (và sau đăng nhập Google, Q18): dùng cookie refresh lấy access token mới. */
  async restore(): Promise<CurrentUser | null> {
    const token = await refreshAccessToken()
    if (!token) return null
    return sessionApi.getMe()
  },

  register: (body: RegisterRequest) => http.post<void>('/auth/register', body).then((res) => res.data),

  verifyEmail: (token: string) => http.post<void>('/auth/email-verifications', { token }),

  requestEmailVerification: (email: string) =>
    http.post<void>('/auth/email-verification-requests', { email }),

  requestPasswordReset: (email: string) => http.post<void>('/auth/password-reset-requests', { email }),

  resetPassword: (body: { token: string; newPassword: string }) =>
    http.post<void>('/auth/password-resets', body),

  updateProfile: (body: UpdateProfileRequest) =>
    http.patch<CurrentUser>('/users/me', body).then((res) => res.data),

  changePassword: (body: ChangePasswordRequest) => http.post<void>('/users/me/password-changes', body),
}
