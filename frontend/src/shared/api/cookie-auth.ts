import axios, { isAxiosError } from 'axios'
import { env } from '@/shared/config'
import { accessTokenStore } from './access-token'
import { toApiError } from './api-error'

export interface TokenResponse {
  accessToken: string
  tokenType: 'Bearer'
  expiresIn: number
}

interface CsrfResponse {
  headerName: string
  token: string
}

/**
 * Client riêng cho các endpoint xác thực bằng cookie refresh (`/auth/refresh`, `/auth/logout`).
 * Không có interceptor của `http` để tránh vòng lặp refresh, và tự gắn CSRF header thay vì
 * dựa vào cơ chế XSRF tự động của Axios (chỉ chạy khi cùng origin).
 */
const authHttp = axios.create({
  baseURL: env.apiBaseUrl,
  withCredentials: true,
  withXSRFToken: false,
  timeout: 15_000,
})

const CSRF_COOKIE = 'XSRF-TOKEN'
const CSRF_HEADER = 'X-XSRF-TOKEN'

function readCookie(name: string): string | null {
  if (typeof document === 'undefined') return null
  const entry = document.cookie.split('; ').find((part) => part.startsWith(`${name}=`))
  return entry ? decodeURIComponent(entry.slice(name.length + 1)) : null
}

/**
 * Lấy CSRF header. Ưu tiên cookie XSRF-TOKEN (luôn là giá trị mới nhất backend đặt);
 * không có cookie hoặc `force` thì gọi GET /auth/csrf.
 */
async function csrfHeaders(force = false): Promise<Record<string, string>> {
  const fromCookie = force ? null : readCookie(CSRF_COOKIE)
  if (fromCookie) return { [CSRF_HEADER]: fromCookie }
  const { data } = await authHttp.get<CsrfResponse>('/auth/csrf')
  return { [data.headerName]: data.token }
}

function isCsrfRejection(error: unknown) {
  return (
    isAxiosError(error) &&
    error.response?.status === 403 &&
    (error.response.data as { code?: string } | undefined)?.code === 'CSRF_INVALID'
  )
}

/**
 * POST tới endpoint xác thực bằng cookie, kèm CSRF header.
 * Bị từ chối vì CSRF thì lấy token mới và thử lại đúng một lần: backend chặn ở filter CSRF
 * trước khi đụng tới refresh token, nên thử lại không làm tiêu thụ token hai lần.
 */
export async function cookieAuthPost<T>(path: string): Promise<T> {
  try {
    const { data } = await authHttp.post<T>(path, null, { headers: await csrfHeaders() })
    return data
  } catch (error) {
    if (!isCsrfRejection(error)) throw toApiError(error)
  }
  try {
    const { data } = await authHttp.post<T>(path, null, { headers: await csrfHeaders(true) })
    return data
  } catch (error) {
    throw toApiError(error)
  }
}

/** Khóa giữa các tab: cookie refresh dùng chung, hai tab không được cùng xoay một token. */
function withRefreshLock<T>(task: () => Promise<T>): Promise<T> {
  if (typeof navigator !== 'undefined' && navigator.locks) {
    return navigator.locks.request('datsan:auth-refresh', task)
  }
  return task()
}

/** Gộp nhiều lời gọi đồng thời trong một tab vào một lần refresh duy nhất. */
let refreshPromise: Promise<string | null> | null = null

/**
 * Đổi cookie refresh lấy access token mới.
 * - Trả token khi thành công.
 * - Trả `null` khi phiên chắc chắn không dùng được (401/403): không có cookie, hết hạn, bị thu hồi, tài khoản bị khóa.
 * - Ném `ApiError` khi lỗi tạm thời (mất mạng, 5xx): phiên có thể vẫn còn, không coi là đã đăng xuất.
 *
 * Không tự thử lại refresh: nếu backend đã xoay token mà response bị mất, gửi lại token cũ
 * sẽ bị coi là dùng lại và thu hồi phiên (thiet-ke-xac-thuc-jwt-google.md mục 7).
 */
export function refreshAccessToken(): Promise<string | null> {
  refreshPromise ??= (async () => {
    const startedAt = accessTokenStore.generation()
    try {
      const data = await withRefreshLock(() => cookieAuthPost<TokenResponse>('/auth/refresh'))
      // Người dùng đăng xuất trong lúc refresh đang chạy: bỏ kết quả.
      if (accessTokenStore.generation() !== startedAt) return null
      accessTokenStore.set(data.accessToken)
      return data.accessToken
    } catch (error) {
      const apiError = toApiError(error)
      if (apiError.status === 401 || apiError.status === 403) {
        accessTokenStore.set(null)
        return null
      }
      throw apiError
    }
  })().finally(() => {
    refreshPromise = null
  })
  return refreshPromise
}
