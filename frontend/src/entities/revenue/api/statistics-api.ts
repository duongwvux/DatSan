import { queryOptions } from '@tanstack/react-query'
import { http, type IsoDate, type PageResponse } from '@/shared/api'
import type {
  CommissionStatement,
  MonthlyCommission,
  OwnerStatistics,
  RemitStatementRequest,
} from '../model/types'

type StatsParams = { from: IsoDate; to: IsoDate; granularity: OwnerStatistics['granularity'] }

export const statisticsApi = {
  owner: (params: StatsParams) =>
    http.get<OwnerStatistics>('/owner/statistics', { params }).then((res) => res.data),
  commissions: (month: string) =>
    http.get<MonthlyCommission>('/owner/commissions', { params: { month } }).then((res) => res.data),
  statements: () =>
    http
      .get<PageResponse<CommissionStatement>>('/owner/commission-statements', { params: { size: 24 } })
      .then((res) => res.data.items),
  remit: (statementId: string, body: RemitStatementRequest) =>
    http
      .post<CommissionStatement>(`/owner/commission-statements/${statementId}/remittances`, body)
      .then((res) => res.data),
}

export const statisticsQueries = {
  owner: (params: StatsParams) =>
    queryOptions({
      queryKey: ['owner', 'statistics', params] as const,
      queryFn: () => statisticsApi.owner(params),
    }),
  commissions: (month: string) =>
    queryOptions({
      queryKey: ['owner', 'commissions', month] as const,
      queryFn: () => statisticsApi.commissions(month),
    }),
  statements: () =>
    queryOptions({
      queryKey: ['owner', 'commission-statements'] as const,
      queryFn: statisticsApi.statements,
    }),
}
