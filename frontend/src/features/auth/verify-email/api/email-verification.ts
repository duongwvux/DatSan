import { http } from '@/shared/api'

export const emailVerificationApi = {
  /** 204 khi thành công; 400 `EMAIL_VERIFICATION_TOKEN_INVALID` khi link sai, hết hạn (24h) hoặc đã dùng. */
  verify: (token: string) => http.post<void>('/auth/email-verifications', { token }),

  /** Luôn 202 để không lộ email có tồn tại hay đã xác thực. Backend có cooldown 60 giây. */
  resend: (email: string) => http.post<void>('/auth/email-verification-requests', { email }),
}
