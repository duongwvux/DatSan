import { ApiError } from '@/shared/api'

function minutesFrom(seconds: number | undefined) {
  return Math.max(1, Math.ceil((seconds ?? 15 * 60) / 60))
}

/** Lỗi khi đăng nhập bằng email/mật khẩu (POST /auth/login). */
export function loginErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.is('LOGIN_TEMPORARILY_LOCKED')) {
      return `Bạn đã nhập sai quá nhiều lần. Vui lòng thử lại sau ${minutesFrom(error.retryAfterSeconds)} phút.`
    }
    if (error.is('INVALID_CREDENTIALS')) return 'Email hoặc mật khẩu không đúng.'
    if (error.is('ACCOUNT_LOCKED')) {
      return 'Tài khoản của bạn đã bị quản trị viên khóa. Vui lòng liên hệ hỗ trợ để biết thêm.'
    }
    if (error.is('RATE_LIMIT_EXCEEDED')) return 'Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.'
    return error.message
  }
  return 'Đã có lỗi xảy ra. Vui lòng thử lại.'
}

/**
 * Mã lỗi backend gắn vào `/login?error=...` khi đăng nhập Google không thành công
 * (GoogleLoginFailureHandler, GoogleLoginSuccessHandler).
 */
const GOOGLE_ERRORS: Record<string, string> = {
  OAUTH2_CANCELLED: 'Bạn đã hủy đăng nhập bằng Google.',
  OAUTH2_LOGIN_FAILED: 'Không đăng nhập được bằng Google. Vui lòng thử lại.',
  OAUTH2_EMAIL_NOT_VERIFIED: 'Tài khoản Google này chưa xác minh email. Hãy đăng ký bằng email và mật khẩu.',
  OAUTH2_ACCOUNT_LINK_REQUIRED: 'Email này đã có tài khoản DatSan. Hãy đăng nhập bằng email và mật khẩu.',
  ACCOUNT_LOCKED: 'Tài khoản của bạn đang bị khóa. Vui lòng liên hệ hỗ trợ.',
}

export function googleLoginErrorMessage(code: string | null): string | null {
  if (!code) return null
  return GOOGLE_ERRORS[code] ?? GOOGLE_ERRORS.OAUTH2_LOGIN_FAILED
}
