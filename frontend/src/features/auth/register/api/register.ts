import type { RegisterRequest } from '@/entities/session'
import { http } from '@/shared/api'

/** Đăng ký thành công chưa cấp phiên: người dùng phải xác thực email rồi đăng nhập. */
export interface RegisterResponse {
  status: 'PENDING_EMAIL_VERIFICATION'
  email: string
}

export const register = (body: RegisterRequest) =>
  http.post<RegisterResponse>('/auth/register', body).then((res) => res.data)
