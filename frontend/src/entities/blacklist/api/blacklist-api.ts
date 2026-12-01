import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type { BlacklistEntry, CreateBlacklistEntryRequest } from '../model/types'

export const blacklistApi = {
  list: (includeRemoved: boolean) =>
    http
      .get<PageResponse<BlacklistEntry>>('/owner/blacklist-entries', {
        params: { includeRemoved, size: 100 },
      })
      .then((res) => res.data.items),
  create: (body: CreateBlacklistEntryRequest) =>
    http.post<BlacklistEntry>('/owner/blacklist-entries', body).then((res) => res.data),
  remove: (entryId: string) => http.delete<void>(`/owner/blacklist-entries/${entryId}`),
}

export const blacklistQueries = {
  all: () => ['owner', 'blacklist'] as const,
  list: (includeRemoved: boolean) =>
    queryOptions({
      queryKey: [...blacklistQueries.all(), includeRemoved] as const,
      queryFn: () => blacklistApi.list(includeRemoved),
    }),
}
