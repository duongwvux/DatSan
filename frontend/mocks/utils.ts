import { HttpResponse } from 'msw'
import type { ApiErrorResponse, FieldErrorResponse, PageResponse } from '@/shared/api'
import { db, persist, type MockUser } from './db'
import { tick } from './logic'

export const api = (path: string) => `*/api/v1${path}`

export function error(status: number, code: string, message: string, errors: FieldErrorResponse[] = []) {
  const body: ApiErrorResponse = { code, message, timestamp: new Date().toISOString(), errors }
  return HttpResponse.json(body, { status })
}

export const notFound = () => error(404, 'RESOURCE_NOT_FOUND', 'Không tìm thấy dữ liệu.')
export const invalidState = (message = 'Trạng thái đơn đã thay đổi, vui lòng tải lại.') =>
  error(409, 'BOOKING_INVALID_STATE', message)
export const validation = (field: string, code: string, message: string) =>
  error(400, 'VALIDATION_FAILED', 'Dữ liệu gửi lên không hợp lệ.', [{ field, code, message }])

export function paginate<T>(items: T[], url: URL, defaultSize = 20): PageResponse<T> {
  const page = Number(url.searchParams.get('page') ?? 0)
  const size = Number(url.searchParams.get('size') ?? defaultSize)
  return {
    items: items.slice(page * size, (page + 1) * size),
    page,
    size,
    totalElements: items.length,
    totalPages: Math.ceil(items.length / size),
  }
}

/* ---------- Phiên đăng nhập giả: lưu id người dùng như cookie refresh ---------- */

const SESSION_KEY = 'datsan.mock.session'

export const mockSession = {
  userId: () => sessionStorage.getItem(SESSION_KEY),
  set: (userId: string | null) =>
    userId ? sessionStorage.setItem(SESSION_KEY, userId) : sessionStorage.removeItem(SESSION_KEY),
}

export function currentUser(): MockUser | null {
  const id = mockSession.userId()
  const user = id ? db.users.find((item) => item.id === id) : undefined
  if (!user || user.status === 'LOCKED') return null
  return user
}

type Params = Record<string, string | readonly string[] | undefined>
interface Info {
  request: Request
  params: Params
}

/**
 * Bọc handler: chạy tác vụ tự động (A1–A5), kiểm tra đăng nhập/vai trò, rồi lưu dữ liệu sau khi xử lý.
 * `role = null` là công khai (`user` có thể null).
 */
export function guarded(
  role: 'MEMBER' | 'OWNER' | 'ADMIN' | null,
  resolver: (info: Info & { user: MockUser }) => Response | Promise<Response>,
) {
  return async (info: Info): Promise<Response> => {
    tick()
    const user = currentUser()
    if (role && !user) return error(401, 'AUTHENTICATION_REQUIRED', 'Vui lòng đăng nhập.')
    if (role && user && !user.roles.includes(role))
      return error(403, 'ACCESS_DENIED', 'Bạn không có quyền thực hiện thao tác này.')
    const result = await resolver({ ...info, user: user as MockUser })
    persist()
    return result
  }
}

export const param = (params: Record<string, string | readonly string[] | undefined>, key: string) =>
  String(params[key] ?? '')
