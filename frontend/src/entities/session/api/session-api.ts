import { queryOptions } from '@tanstack/react-query'
import { cookieAuthPost, http, refreshAccessToken, type TokenResponse, type Uuid } from '@/shared/api'
import type { CurrentUser, SignInMethods, UpdateProfileRequest } from '../model/types'

let restorePromise: Promise<CurrentUser | null> | null = null

/**
 * API phiên dùng chung. Các luồng auth riêng (đăng ký, xác thực email, quên/đặt lại/đổi mật khẩu)
 * gọi API trong `features/auth/*`.
 */
export const sessionApi = {
  login: (body: { email: string; password: string }) =>
    http.post<TokenResponse>('/auth/login', body).then((res) => res.data),

  /** Xác thực bằng cookie refresh + CSRF; không cần access token còn hạn. Idempotent. */
  logout: () => cookieAuthPost<void>('/auth/logout'),

  getMe: () => http.get<CurrentUser>('/users/me').then((res) => res.data),

  getSignInMethods: () => http.get<SignInMethods>('/users/me/sign-in-methods').then((res) => res.data),

  /**
   * Khôi phục phiên bằng cookie refresh: đổi lấy access token rồi tải User.
   * Mọi nơi (bootstrap khi tải trang, trang callback Google, tab khác vừa đăng nhập) dùng chung
   * một tác vụ đang chạy để không gửi hai request refresh liên tiếp với cùng một cookie.
   *
   * Trả `null` nếu không có phiên. Ném `ApiError` nếu lỗi tạm thời (mất mạng, 5xx).
   */
  restore(): Promise<CurrentUser | null> {
    restorePromise ??= (async () => {
      const token = await refreshAccessToken()
      if (!token) return null
      return sessionApi.getMe()
    })().finally(() => {
      restorePromise = null
    })
    return restorePromise
  },

  updateProfile: (body: UpdateProfileRequest) =>
    http.patch<CurrentUser>('/users/me', body).then((res) => res.data),
}

export const sessionQueries = {
  /** Gắn userId vào key để không dùng nhầm dữ liệu của tài khoản trước khi đổi người dùng. */
  signInMethods: (userId: Uuid) =>
    queryOptions({
      queryKey: ['session', userId, 'sign-in-methods'] as const,
      queryFn: sessionApi.getSignInMethods,
      staleTime: 5 * 60_000,
    }),
}
