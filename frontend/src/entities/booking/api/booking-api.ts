import { queryOptions } from '@tanstack/react-query'
import { http, type PageResponse } from '@/shared/api'
import type {
  Booking,
  BookingGroup,
  BookingQuote,
  BookingQuoteRequest,
  BookingResultRequest,
  CreateBookingRequest,
  CreateGuestBookingRequest,
  OwnerBooking,
  OwnerBookingParams,
  OwnerCancelBookingRequest,
} from '../model/types'

const idempotent = (key: string) => ({ headers: { 'Idempotency-Key': key } })

export const bookingApi = {
  quote: (body: BookingQuoteRequest) =>
    http.post<BookingQuote>('/booking-quotes', body).then((res) => res.data),

  /** Bắt buộc Idempotency-Key (mục 5.2). */
  create: (body: CreateBookingRequest, idempotencyKey: string) =>
    http.post<Booking>('/bookings', body, idempotent(idempotencyKey)).then((res) => res.data),

  list: (params: { group: BookingGroup; page?: number; size?: number }) =>
    http.get<PageResponse<Booking>>('/bookings', { params }).then((res) => res.data),

  get: (bookingId: string) => http.get<Booking>(`/bookings/${bookingId}`).then((res) => res.data),

  cancel: (bookingId: string, reason?: string) =>
    http
      .post<Booking>(`/bookings/${bookingId}/cancellations`, { reason: reason || null })
      .then((res) => res.data),
}

export const ownerBookingApi = {
  list: (params: OwnerBookingParams) =>
    http.get<PageResponse<OwnerBooking>>('/owner/bookings', { params }).then((res) => res.data),
  approve: (bookingId: string) =>
    http.post<OwnerBooking>(`/owner/bookings/${bookingId}/approvals`).then((res) => res.data),
  reject: (bookingId: string, reason: string) =>
    http.post<OwnerBooking>(`/owner/bookings/${bookingId}/rejections`, { reason }).then((res) => res.data),
  /** Hủy đơn Guest có hoàn tiền bắt buộc Idempotency-Key. */
  cancel: (bookingId: string, body: OwnerCancelBookingRequest, idempotencyKey?: string) =>
    http
      .post<OwnerBooking>(
        `/owner/bookings/${bookingId}/cancellations`,
        body,
        idempotencyKey ? idempotent(idempotencyKey) : undefined,
      )
      .then((res) => res.data),
  result: (bookingId: string, body: BookingResultRequest) =>
    http.post<OwnerBooking>(`/owner/bookings/${bookingId}/results`, body).then((res) => res.data),
  setReceipt: (bookingId: string, actualReceived: number) =>
    http
      .put<OwnerBooking>(`/owner/bookings/${bookingId}/receipt`, { actualReceived })
      .then((res) => res.data),
  createGuest: (body: CreateGuestBookingRequest, idempotencyKey: string) =>
    http
      .post<OwnerBooking>('/owner/guest-bookings', body, idempotent(idempotencyKey))
      .then((res) => res.data),
}

export const bookingQueries = {
  all: () => ['bookings'] as const,
  list: (group: BookingGroup, page: number) =>
    queryOptions({
      queryKey: [...bookingQueries.all(), 'list', group, page] as const,
      queryFn: () => bookingApi.list({ group, page, size: 10 }),
    }),
  detail: (bookingId: string) =>
    queryOptions({
      queryKey: [...bookingQueries.all(), 'detail', bookingId] as const,
      queryFn: () => bookingApi.get(bookingId),
    }),
  ownerAll: () => ['owner', 'bookings'] as const,
  ownerList: (params: OwnerBookingParams) =>
    queryOptions({
      queryKey: [...bookingQueries.ownerAll(), params] as const,
      queryFn: () => ownerBookingApi.list(params),
    }),
}
