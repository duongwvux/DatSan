import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { env } from '@/shared/config'
import { accessTokenStore } from './access-token'
import { toApiError } from './api-error'
import { refreshAccessToken } from './cookie-auth'

/** Axios instance dùng chung cho mọi API nội bộ `/api/v1`. */
export const http = axios.create({
  baseURL: env.apiBaseUrl,
  withCredentials: true, // gửi cookie refresh token
  timeout: 15_000,
  headers: { 'Content-Type': 'application/json' },
})

http.interceptors.request.use((config) => {
  const token = accessTokenStore.get()
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

/**
 * Gọi khi đang dùng mà phiên hết hiệu lực (refresh bị từ chối). Tầng app đăng ký để xóa
 * người dùng khỏi store; `shared` không biết gì về entity session.
 */
let sessionExpiredHandler: (() => void) | null = null

export function onSessionExpired(handler: (() => void) | null) {
  sessionExpiredHandler = handler
}

type RetriableConfig = InternalAxiosRequestConfig & { _retried?: boolean }

/** API `/auth/*` không bao giờ tự refresh: login/register/reset trả 401 là lỗi nghiệp vụ. */
const isAuthEndpoint = (url: string | undefined) => !!url && /(^|\/)auth\//.test(url)

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError) => {
    const config = error.config as RetriableConfig | undefined
    const shouldRefresh =
      error.response?.status === 401 &&
      config !== undefined &&
      !config._retried &&
      !isAuthEndpoint(config.url)

    if (shouldRefresh) {
      config._retried = true
      // Lỗi tạm thời khi refresh (mất mạng) ném ra ở đây, phiên phía client được giữ nguyên.
      const token = await refreshAccessToken()
      if (token) {
        config.headers.Authorization = `Bearer ${token}`
        return http(config)
      }
      sessionExpiredHandler?.()
    }

    const apiError = toApiError(error)
    // Admin khóa tài khoản giữa phiên: backend đã thu hồi phiên, client cũng phải bỏ.
    if (apiError.is('ACCOUNT_LOCKED') && !isAuthEndpoint(config?.url)) sessionExpiredHandler?.()

    return Promise.reject(apiError)
  },
)
