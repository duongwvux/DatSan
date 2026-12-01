import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type { AdminUser, AdminUserParams } from '../model/types'

export const adminUserApi = {
  list: (params: AdminUserParams) =>
    http.get<PageResponse<AdminUser>>('/admin/users', { params }).then((res) => res.data),
  lock: (userId: string, reason: string) =>
    http.post<AdminUser>(`/admin/users/${userId}/locks`, { reason }).then((res) => res.data),
  unlock: (userId: string) => http.delete<void>(`/admin/users/${userId}/locks`),
}

export const adminUserQueries = {
  all: () => ['admin', 'users'] as const,
  list: (params: AdminUserParams) =>
    queryOptions({
      queryKey: [...adminUserQueries.all(), params] as const,
      queryFn: () => adminUserApi.list(params),
    }),
}
