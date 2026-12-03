import { http } from '@/shared/api'

export const passwordResetApi = {
  /** Luôn 202 để không lộ email có tồn tại hay có mật khẩu. Link hết hạn sau 15 phút. */
  request: (email: string) => http.post<void>('/auth/password-reset-requests', { email }),

  /**
   * 204 khi thành công. Backend thu hồi mọi phiên của tài khoản và không cấp phiên mới.
   * 400 `PASSWORD_RESET_TOKEN_INVALID` khi link sai, hết hạn hoặc đã dùng;
   * 400 `VALIDATION_FAILED` (field `newPassword`) khi mật khẩu không đạt chính sách.
   */
  reset: (token: string, newPassword: string) =>
    http.post<void>('/auth/password-resets', { token, newPassword }),
}
