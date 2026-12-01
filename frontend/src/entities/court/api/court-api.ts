import { queryOptions } from '@tanstack/react-query'
import { http, type IsoDate, type PageResponse } from '@/shared/api'
import type {
  Court,
  CourtAvailability,
  CourtBlock,
  CourtOpeningHour,
  CreateBlockRequest,
  CreateCourtRequest,
  PriceRule,
  PriceRuleRequest,
  UpdateCourtRequest,
} from '../model/types'

export const courtApi = {
  /** Chỉ người đã đăng nhập (Q09). */
  availability: (courtId: string, date: IsoDate) =>
    http
      .get<CourtAvailability>(`/courts/${courtId}/availability`, { params: { date } })
      .then((res) => res.data),
}

export const ownerCourtApi = {
  list: () =>
    http
      .get<PageResponse<Court>>('/owner/venue/courts', { params: { size: 100 } })
      .then((res) => res.data.items),
  create: (body: CreateCourtRequest) => http.post<Court>('/owner/venue/courts', body).then((res) => res.data),
  update: (courtId: string, body: UpdateCourtRequest) =>
    http.patch<Court>(`/owner/courts/${courtId}`, body).then((res) => res.data),
  setOpeningHours: (courtId: string, openingHours: CourtOpeningHour[]) =>
    http.put<Court>(`/owner/courts/${courtId}/opening-hours`, { openingHours }).then((res) => res.data),

  listPriceRules: (courtId: string) =>
    http
      .get<PageResponse<PriceRule>>(`/owner/courts/${courtId}/price-rules`, { params: { size: 100 } })
      .then((res) => res.data.items),
  createPriceRule: (courtId: string, body: PriceRuleRequest) =>
    http.post<PriceRule>(`/owner/courts/${courtId}/price-rules`, body).then((res) => res.data),
  updatePriceRule: (ruleId: string, body: Partial<PriceRuleRequest>) =>
    http.patch<PriceRule>(`/owner/price-rules/${ruleId}`, body).then((res) => res.data),
  deletePriceRule: (ruleId: string) => http.delete<void>(`/owner/price-rules/${ruleId}`),

  listBlocks: (courtId: string) =>
    http
      .get<PageResponse<CourtBlock>>(`/owner/courts/${courtId}/blocks`, { params: { size: 100 } })
      .then((res) => res.data.items),
  createBlock: (courtId: string, body: CreateBlockRequest) =>
    http.post<CourtBlock>(`/owner/courts/${courtId}/blocks`, body).then((res) => res.data),
  deleteBlock: (blockId: string) => http.delete<void>(`/owner/blocks/${blockId}`),
}

export const courtQueries = {
  availabilityAll: () => ['courts', 'availability'] as const,
  availability: (courtId: string, date: IsoDate) =>
    queryOptions({
      queryKey: [...courtQueries.availabilityAll(), courtId, date] as const,
      queryFn: () => courtApi.availability(courtId, date),
      staleTime: 10_000,
    }),
  ownerAll: () => ['owner', 'courts'] as const,
  ownerList: () =>
    queryOptions({
      queryKey: courtQueries.ownerAll(),
      queryFn: ownerCourtApi.list,
    }),
  priceRules: (courtId: string) =>
    queryOptions({
      queryKey: [...courtQueries.ownerAll(), courtId, 'price-rules'] as const,
      queryFn: () => ownerCourtApi.listPriceRules(courtId),
    }),
  blocks: (courtId: string) =>
    queryOptions({
      queryKey: [...courtQueries.ownerAll(), courtId, 'blocks'] as const,
      queryFn: () => ownerCourtApi.listBlocks(courtId),
    }),
}
