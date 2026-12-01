import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type {
  AdminOwnerApplication,
  AdminOwnerApplicationParams,
  OwnerApplication,
  OwnerApplicationDecisionRequest,
  OwnerApplicationRequest,
} from '../model/types'

export const ownerApplicationApi = {
  submit: (body: OwnerApplicationRequest) =>
    http.post<OwnerApplication>('/owner-applications', body).then((res) => res.data),
  /** Hồ sơ gần nhất của mình; 404 nếu chưa nộp lần nào. */
  mine: () => http.get<OwnerApplication>('/owner-applications/me').then((res) => res.data),

  adminList: (params: AdminOwnerApplicationParams) =>
    http
      .get<PageResponse<AdminOwnerApplication>>('/admin/owner-applications', { params })
      .then((res) => res.data),
  adminGet: (id: string) =>
    http.get<AdminOwnerApplication>(`/admin/owner-applications/${id}`).then((res) => res.data),
  decide: (id: string, body: OwnerApplicationDecisionRequest) =>
    http
      .post<AdminOwnerApplication>(`/admin/owner-applications/${id}/decisions`, body)
      .then((res) => res.data),
}

export const ownerApplicationQueries = {
  mine: () =>
    queryOptions({
      queryKey: ['owner-applications', 'me'] as const,
      queryFn: ownerApplicationApi.mine,
    }),
  adminAll: () => ['admin', 'owner-applications'] as const,
  adminList: (params: AdminOwnerApplicationParams) =>
    queryOptions({
      queryKey: [...ownerApplicationQueries.adminAll(), 'list', params] as const,
      queryFn: () => ownerApplicationApi.adminList(params),
    }),
  adminDetail: (id: string) =>
    queryOptions({
      queryKey: [...ownerApplicationQueries.adminAll(), 'detail', id] as const,
      queryFn: () => ownerApplicationApi.adminGet(id),
    }),
}
