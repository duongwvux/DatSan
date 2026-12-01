import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type { Sport } from '../model/types'

export const sportApi = {
  list: () =>
    http.get<PageResponse<Sport>>('/sports', { params: { size: 100 } }).then((res) => res.data.items),
}

export const sportQueries = {
  list: () =>
    queryOptions({
      queryKey: ['sports'] as const,
      queryFn: sportApi.list,
      staleTime: 60 * 60_000,
    }),
}
