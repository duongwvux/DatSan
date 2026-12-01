import { ApiError } from '@/shared/api'

/** Thông báo lỗi đăng nhập theo `error.code` (khóa tạm 5 lần sai, bị admin khóa…). */
export function loginErrorMessage(error: unknown) {
  if (!(error instanceof ApiError)) return 'Đăng nhập không thành công. Vui lòng thử lại.'
  switch (error.code) {
    case 'INVALID_CREDENTIALS':
      return 'Email hoặc mật khẩu không đúng.'
    case 'LOGIN_TEMPORARILY_LOCKED': {
      const minutes = error.retryAfterSeconds ? Math.ceil(error.retryAfterSeconds / 60) : 15
      return `Bạn đã nhập sai mật khẩu 5 lần. Vui lòng thử lại sau ${minutes} phút hoặc đặt lại mật khẩu.`
    }
    case 'ACCOUNT_LOCKED':
      return 'Tài khoản của bạn đã bị quản trị viên khóa. Vui lòng liên hệ hỗ trợ để biết thêm.'
    case 'RATE_LIMIT_EXCEEDED':
      return 'Bạn thao tác quá nhanh. Vui lòng thử lại sau ít phút.'
    default:
      return error.message
  }
}
