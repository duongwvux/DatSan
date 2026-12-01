import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type { Review, ReviewRequest } from '../model/types'

export const reviewApi = {
  listByVenue: (venueId: string, page: number) =>
    http
      .get<PageResponse<Review>>(`/venues/${venueId}/reviews`, {
        params: { page, size: 5, sort: 'createdAt,desc' },
      })
      .then((res) => res.data),
  create: (bookingId: string, body: ReviewRequest) =>
    http.post<Review>(`/bookings/${bookingId}/reviews`, body).then((res) => res.data),
  update: (reviewId: string, body: ReviewRequest) =>
    http.patch<Review>(`/reviews/${reviewId}`, body).then((res) => res.data),
}

export const reviewQueries = {
  byVenue: (venueId: string, page: number) =>
    queryOptions({
      queryKey: ['reviews', 'venue', venueId, page] as const,
      queryFn: () => reviewApi.listByVenue(venueId, page),
    }),
}
