import { queryOptions } from '@tanstack/react-query'
import { http } from '@/shared/api'
import type { AppNotification, NotificationPage } from '../model/types'

export const notificationApi = {
  list: (page = 0) =>
    http
      .get<NotificationPage>('/notifications', { params: { page, size: 10, sort: 'createdAt,desc' } })
      .then((res) => res.data),
  /** PATCH chỉ nhận `read: true` (mục 6.1). */
  markRead: (notificationId: string) =>
    http.patch<AppNotification>(`/notifications/${notificationId}`, { read: true }).then((res) => res.data),
}

export const notificationQueries = {
  all: () => ['notifications'] as const,
  list: (page = 0) =>
    queryOptions({
      queryKey: [...notificationQueries.all(), page] as const,
      queryFn: () => notificationApi.list(page),
      refetchInterval: 60_000,
    }),
}
