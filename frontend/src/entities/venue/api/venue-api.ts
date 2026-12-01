import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type {
  OwnerVenue,
  UpdateOwnerVenueRequest,
  UpdatePayoutAccountRequest,
  VenueDetail,
  VenueSearchParams,
  VenueSummary,
} from '../model/types'

export const venueApi = {
  search: (params: VenueSearchParams) =>
    http.get<PageResponse<VenueSummary>>('/venues', { params }).then((res) => res.data),

  get: (venueId: string) => http.get<VenueDetail>(`/venues/${venueId}`).then((res) => res.data),
}

export const ownerVenueApi = {
  get: () => http.get<OwnerVenue>('/owner/venue').then((res) => res.data),
  update: (body: UpdateOwnerVenueRequest) =>
    http.patch<OwnerVenue>('/owner/venue', body).then((res) => res.data),
  setPayoutAccount: (body: UpdatePayoutAccountRequest) =>
    http.put<OwnerVenue>('/owner/venue/payout-account', body).then((res) => res.data),
}

/** Query key tập trung — dùng chung để invalidate. */
export const venueQueries = {
  all: () => ['venues'] as const,
  search: (params: VenueSearchParams) =>
    queryOptions({
      queryKey: [...venueQueries.all(), 'search', params] as const,
      queryFn: () => venueApi.search(params),
    }),
  detail: (venueId: string) =>
    queryOptions({
      queryKey: [...venueQueries.all(), 'detail', venueId] as const,
      queryFn: () => venueApi.get(venueId),
    }),
  owner: () =>
    queryOptions({
      queryKey: ['owner', 'venue'] as const,
      queryFn: ownerVenueApi.get,
    }),
}
