import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type { CreateReportRequest, Report, ReportStatus } from '../model/types'

export const reportApi = {
  create: (body: CreateReportRequest) => http.post<Report>('/reports', body).then((res) => res.data),
  mine: () =>
    http.get<PageResponse<Report>>('/reports/me', { params: { size: 50 } }).then((res) => res.data.items),
  adminList: (status: ReportStatus) =>
    http
      .get<PageResponse<Report>>('/admin/reports', { params: { status, size: 50 } })
      .then((res) => res.data.items),
  resolve: (reportId: string, note: string) =>
    http.post<Report>(`/admin/reports/${reportId}/resolutions`, { note }).then((res) => res.data),
}

export const reportQueries = {
  mine: () => queryOptions({ queryKey: ['reports', 'me'] as const, queryFn: reportApi.mine }),
  adminAll: () => ['admin', 'reports'] as const,
  adminList: (status: ReportStatus) =>
    queryOptions({
      queryKey: [...reportQueries.adminAll(), status] as const,
      queryFn: () => reportApi.adminList(status),
    }),
}
